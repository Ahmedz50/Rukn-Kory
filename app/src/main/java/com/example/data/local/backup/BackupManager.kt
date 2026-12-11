package com.example.data.local.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.entities.AccountEntity
import com.example.data.local.db.entities.CurrencyEntity
import com.example.data.local.db.entities.DebtEntity
import com.example.data.local.db.entities.DebtPaymentEntity
import com.example.data.local.db.entities.PersonEntity
import com.example.data.local.db.entities.SettingEntity
import com.example.data.local.db.entities.TransactionEntity
import com.example.data.local.preferences.UserPreferencesRepository
import com.example.domain.model.AccountType
import com.example.domain.model.BackupPreview
import com.example.domain.model.BackupResult
import com.example.domain.model.DebtStatus
import com.example.domain.model.DebtType
import com.example.domain.model.RestoreResult
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionType
import com.example.domain.util.DateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val database: AppDatabase,
    private val preferencesRepository: UserPreferencesRepository
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 2
        private const val ENTRY_METADATA = "metadata.json"
        private const val ENTRY_PAYLOAD_PLAIN = "backup_payload.json"
        private const val ENTRY_PAYLOAD_ENC = "backup_payload.enc"
        private const val ENTRY_DB_SNAPSHOT = "alrukn_database.db"
        private const val MAX_ENTRY_BYTES = 50L * 1024L * 1024L
    }

    private data class ParsedPayload(
        val currencies: List<CurrencyEntity>,
        val accounts: List<AccountEntity>,
        val persons: List<PersonEntity>,
        val debts: List<DebtEntity>,
        val debtPayments: List<DebtPaymentEntity>,
        val transactions: List<TransactionEntity>,
        val settings: List<SettingEntity>
    )

    private data class ReadBackupBundle(
        val preview: BackupPreview,
        val payload: ParsedPayload?
    )

    fun defaultBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val ts = DateTimeUtils.formatBackupFileTimestamp(nowMillis)
        return "AlRukn_Backup_$ts.zip"
    }

    suspend fun createBackupToUri(
        outputUri: Uri,
        password: String?
    ): Result<BackupResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPassword = password?.takeIf { it.isNotEmpty() }
            val nowMillis = System.currentTimeMillis()
            val (zipBytes, totalRecords, expectedSha) = buildBackupZipBytes(nowMillis, cleanPassword)

            context.contentResolver.openOutputStream(outputUri)?.use { out ->
                out.write(zipBytes)
                out.flush()
            } ?: error("تعذر فتح مسار الحفظ المحدد")

            // Mandatory verification: re-read the written file and confirm integrity before reporting success
            val verified = context.contentResolver.openInputStream(outputUri)?.use { input ->
                verifyWrittenBackup(input, expectedSha, cleanPassword)
            } ?: false
            if (!verified) {
                error("فشل التحقق من سلامة ملف النسخة الاحتياطية بعد الكتابة")
            }

            val fileName = resolveDisplayName(outputUri) ?: defaultBackupFileName(nowMillis)
            BackupResult(
                fileName = fileName,
                createdAtMillis = nowMillis,
                totalRecords = totalRecords
            )
        }
    }

    suspend fun inspectBackupUri(
        inputUri: Uri,
        password: String?
    ): Result<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val bundle = context.contentResolver.openInputStream(inputUri)?.use { input ->
                readBackupStream(input, password?.takeIf { it.isNotEmpty() })
            } ?: error("تعذر قراءة ملف النسخة الاحتياطية المحدد")
            bundle.preview
        }
    }

    suspend fun restoreFromUri(
        inputUri: Uri,
        password: String?
    ): Result<RestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPassword = password?.takeIf { it.isNotEmpty() }
            val bundle = context.contentResolver.openInputStream(inputUri)?.use { input ->
                readBackupStream(input, cleanPassword)
            } ?: error("تعذر قراءة ملف النسخة الاحتياطية")

            val payload = bundle.payload
                ?: error("النسخة محمية بكلمة مرور؛ يرجى إدخال كلمة المرور أولاً")

            validateReferentialIntegrity(payload)

            // Step 7: Create automatic safety backup of current data before replacing anything
            val safetyName = createSafetyBackup()

            // Step 8 & 9: Transactional atomic restore + post-restore row verification
            database.withTransaction {
                database.transactionDao().deleteAll()
                database.debtDao().deleteAllPayments()
                database.debtDao().deleteAllDebts()
                database.personDao().deleteAll()
                database.accountDao().deleteAll()
                database.currencyDao().deleteAll()
                database.settingDao().deleteAll()

                if (payload.currencies.isNotEmpty()) {
                    database.currencyDao().insertAll(payload.currencies)
                }
                if (payload.accounts.isNotEmpty()) {
                    database.accountDao().insertAll(payload.accounts)
                }
                if (payload.persons.isNotEmpty()) {
                    database.personDao().insertAll(payload.persons)
                }
                if (payload.debts.isNotEmpty()) {
                    database.debtDao().insertAllDebts(payload.debts)
                }
                if (payload.debtPayments.isNotEmpty()) {
                    database.debtDao().insertAllPayments(payload.debtPayments)
                }
                if (payload.transactions.isNotEmpty()) {
                    database.transactionDao().insertAll(payload.transactions)
                }
                if (payload.settings.isNotEmpty()) {
                    database.settingDao().insertAll(payload.settings)
                }

                // Verify integrity after restore inside the same transaction
                val actualCurrencies = database.currencyDao().count()
                val actualAccounts = database.accountDao().count()
                val actualTransactions = database.transactionDao().getAllOnce().size
                val actualPersons = database.personDao().getAllOnce().size
                val actualDebts = database.debtDao().getAllDebtsOnce().size
                val actualPayments = database.debtDao().getAllPaymentsOnce().size

                if (actualCurrencies != payload.currencies.size ||
                    actualAccounts != payload.accounts.size ||
                    actualTransactions != payload.transactions.size ||
                    actualPersons != payload.persons.size ||
                    actualDebts != payload.debts.size ||
                    actualPayments != payload.debtPayments.size
                ) {
                    error("فشل التحقق من تطابق السجلات بعد الاستعادة")
                }
            }

            // Restore theme preference if saved in settings
            payload.settings.firstOrNull { it.key == "theme_mode" }?.let { setting ->
                runCatching { ThemeMode.valueOf(setting.value) }.getOrNull()?.let { mode ->
                    preferencesRepository.setThemeMode(mode)
                }
            }

            RestoreResult(
                safetyBackupFileName = safetyName,
                restoredAccounts = payload.accounts.size,
                restoredTransactions = payload.transactions.size,
                restoredPersons = payload.persons.size,
                restoredDebts = payload.debts.size,
                restoredPayments = payload.debtPayments.size
            )
        }
    }

    private suspend fun createSafetyBackup(): String {
        val now = System.currentTimeMillis()
        val dir = File(context.filesDir, "safety_backups").apply { mkdirs() }
        val fileName = "AlRukn_Safety_${DateTimeUtils.formatBackupFileTimestamp(now)}.zip"
        val file = File(dir, fileName)
        val (zipBytes, _, expectedSha) = buildBackupZipBytes(now, password = null)
        file.outputStream().use { out ->
            out.write(zipBytes)
            out.flush()
        }
        val ok = file.inputStream().use { verifyWrittenBackup(it, expectedSha, null) }
        if (!ok) error("تعذر إنشاء نسخة الأمان التلقائية قبل الاستعادة")
        // Retain at most the 5 most recent safety backups
        dir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(5)
            ?.forEach { it.delete() }
        return fileName
    }

    private suspend fun buildBackupZipBytes(
        nowMillis: Long,
        password: String?
    ): Triple<ByteArray, Int, String> {
        val themeMode = preferencesRepository.themeMode.first()

        // Take a consistent snapshot inside a Room transaction
        val snapshot = database.withTransaction {
            val currencies = database.currencyDao().getAllOnce()
            val accounts = database.accountDao().getAllOnce()
            val persons = database.personDao().getAllOnce()
            val debts = database.debtDao().getAllDebtsOnce()
            val payments = database.debtDao().getAllPaymentsOnce()
            val transactions = database.transactionDao().getAllOnce()
            val settings = database.settingDao().getAllOnce()
                .filterNot { it.key == "theme_mode" } + SettingEntity("theme_mode", themeMode.name)
            ParsedPayload(currencies, accounts, persons, debts, payments, transactions, settings)
        }

        val payloadJson = serializePayload(snapshot).toString().toByteArray(Charsets.UTF_8)
        val payloadSha = BackupCrypto.sha256Hex(payloadJson)
        val payloadEntryBytes = if (password != null && password.isNotEmpty()) {
            BackupCrypto.encrypt(payloadJson, password)
        } else {
            payloadJson
        }
        val isEncrypted = password != null && password.isNotEmpty()

        // Checkpoint SQLite WAL and read database file snapshot when unencrypted
        val dbSnapshotBytes: ByteArray? = if (!isEncrypted) {
            runCatching {
                database.openHelper.writableDatabase.query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)")).close()
                val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
                if (dbFile.exists() && dbFile.length() > 0L) dbFile.readBytes() else null
            }.getOrNull()
        } else {
            null
        }

        val appVersionCode = runCatching {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.longVersionCode.toInt()
        }.getOrDefault(1)

        val metaJson = JSONObject().apply {
            put("backupFormatVersion", CURRENT_FORMAT_VERSION)
            put("appName", "الركن الكوري للإسبيرات")
            put("appVersionCode", appVersionCode)
            put("createdAtMillis", nowMillis)
            put("createdAtIso", Instant.ofEpochMilli(nowMillis).toString())
            put("encrypted", isEncrypted)
            put("checksumSha256", payloadSha)
            put("accountsCount", snapshot.accounts.size)
            put("currenciesCount", snapshot.currencies.size)
            put("personsCount", snapshot.persons.size)
            put("transactionsCount", snapshot.transactions.size)
            put("debtsCount", snapshot.debts.size)
            put("debtPaymentsCount", snapshot.debtPayments.size)
            put("settingsCount", snapshot.settings.size)
        }.toString(2).toByteArray(Charsets.UTF_8)

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry(ENTRY_METADATA))
            zos.write(metaJson)
            zos.closeEntry()

            val payloadName = if (isEncrypted) ENTRY_PAYLOAD_ENC else ENTRY_PAYLOAD_PLAIN
            zos.putNextEntry(ZipEntry(payloadName))
            zos.write(payloadEntryBytes)
            zos.closeEntry()

            if (dbSnapshotBytes != null) {
                zos.putNextEntry(ZipEntry(ENTRY_DB_SNAPSHOT))
                zos.write(dbSnapshotBytes)
                zos.closeEntry()
            }
        }

        val totalRecords = snapshot.accounts.size +
            snapshot.currencies.size +
            snapshot.persons.size +
            snapshot.transactions.size +
            snapshot.debts.size +
            snapshot.debtPayments.size

        return Triple(baos.toByteArray(), totalRecords, payloadSha)
    }

    private fun verifyWrittenBackup(
        input: InputStream,
        expectedSha: String,
        password: String?
    ): Boolean {
        return runCatching {
            val bundle = readBackupStream(input, password)
            val payload = bundle.payload ?: return false
            val reserializedSha = BackupCrypto.sha256Hex(
                serializePayload(payload).toString().toByteArray(Charsets.UTF_8)
            )
            reserializedSha == expectedSha
        }.getOrDefault(false)
    }

    private fun readBackupStream(
        input: InputStream,
        password: String?
    ): ReadBackupBundle {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (!entry.isDirectory && !name.contains("..")) {
                    entries[name] = readBounded(zis)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val metaBytes = entries[ENTRY_METADATA]
            ?: error("ملف النسخة غير صالح: ملف metadata.json مفقود")
        val meta = runCatching { JSONObject(metaBytes.toString(Charsets.UTF_8)) }
            .getOrElse { error("ملف النسخة تالف: تعذر قراءة البيانات التعريفية") }

        val formatVersion = meta.optInt("backupFormatVersion", -1)
        if (formatVersion < 1 || formatVersion > CURRENT_FORMAT_VERSION) {
            error("إصدار النسخة الاحتياطية ($formatVersion) غير متوافق مع هذا الإصدار من التطبيق")
        }

        val isEncrypted = meta.optBoolean("encrypted", false)
        val expectedSha = meta.optString("checksumSha256", "")
        if (expectedSha.isBlank()) {
            error("ملف النسخة الاحتياطية يفتقد رمز التحقق من السلامة")
        }

        val previewBase = BackupPreview(
            formatVersion = formatVersion,
            appVersionCode = meta.optInt("appVersionCode", 1),
            createdAtIso = meta.optString("createdAtIso", ""),
            isEncrypted = isEncrypted,
            needsPassword = false,
            accountsCount = meta.optInt("accountsCount", 0),
            currenciesCount = meta.optInt("currenciesCount", 0),
            personsCount = meta.optInt("personsCount", 0),
            transactionsCount = meta.optInt("transactionsCount", 0),
            debtsCount = meta.optInt("debtsCount", 0),
            debtPaymentsCount = meta.optInt("debtPaymentsCount", 0),
            settingsCount = meta.optInt("settingsCount", 0)
        )

        if (isEncrypted) {
            val encBytes = entries[ENTRY_PAYLOAD_ENC]
                ?: error("ملف النسخة المشفر غير مكتمل")
            if (password.isNullOrEmpty()) {
                return ReadBackupBundle(
                    preview = previewBase.copy(needsPassword = true),
                    payload = null
                )
            }
            val decrypted = runCatching { BackupCrypto.decrypt(encBytes, password) }
                .getOrElse { error("كلمة المرور غير صحيحة أو الملف تالف") }
            val actualSha = BackupCrypto.sha256Hex(decrypted)
            if (actualSha != expectedSha) {
                error("فشل التحقق من سلامة البيانات بعد فك التشفير")
            }
            val parsed = parsePayload(JSONObject(decrypted.toString(Charsets.UTF_8)))
            return ReadBackupBundle(previewBase, parsed)
        } else {
            val plainBytes = entries[ENTRY_PAYLOAD_PLAIN]
                ?: error("ملف بيانات النسخة الاحتياطية غير مكتمل")
            val actualSha = BackupCrypto.sha256Hex(plainBytes)
            if (actualSha != expectedSha) {
                error("ملف النسخة الاحتياطية تالف أو تم تعديله")
            }
            val parsed = parsePayload(JSONObject(plainBytes.toString(Charsets.UTF_8)))
            return ReadBackupBundle(previewBase, parsed)
        }
    }

    private fun readBounded(zis: ZipInputStream): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = zis.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_ENTRY_BYTES) {
                error("حجم ملف النسخة الاحتياطية يتجاوز الحد المسموح")
            }
            baos.write(buf, 0, read)
        }
        return baos.toByteArray()
    }

    private fun validateReferentialIntegrity(payload: ParsedPayload) {
        val currencyCodes = payload.currencies.map { it.code }.toSet()
        val accountIds = payload.accounts.map { it.id }.toSet()
        val personIds = payload.persons.map { it.id }.toSet()
        val debtIds = payload.debts.map { it.id }.toSet()

        require(payload.currencies.isNotEmpty() && payload.accounts.isNotEmpty()) {
            "النسخة الاحتياطية لا تحتوي على حسابات أو عملات صالحة"
        }
        payload.transactions.forEach { tx ->
            require(tx.accountId in accountIds) { "بيانات غير مترابطة: حساب العملية غير موجود" }
            require(tx.currencyCode in currencyCodes) { "بيانات غير مترابطة: عملة العملية غير موجودة" }
            require(tx.amount > 0L) { "بيانات غير صالحة في مبالغ العمليات" }
            require(tx.commissionAmount >= 0L) { "بيانات غير صالحة في عمولة البنك" }
            if (tx.personId != null) {
                require(tx.personId in personIds) { "بيانات غير مترابطة: شخص العملية غير موجود" }
            }
        }
        payload.debts.forEach { debt ->
            require(debt.personId in personIds) { "بيانات غير مترابطة: شخص الدين غير موجود" }
            require(debt.currencyCode in currencyCodes) { "بيانات غير مترابطة: عملة الدين غير موجودة" }
            require(debt.originalAmount > 0L) { "بيانات غير صالحة في مبالغ الديون" }
        }
        payload.debtPayments.forEach { p ->
            require(p.debtId in debtIds) { "بيانات غير مترابطة: سجل الدين للسداد غير موجود" }
            if (p.accountId != null) {
                require(p.accountId in accountIds) { "بيانات غير مترابطة: حساب السداد غير موجود" }
            }
            require(p.amount > 0L) { "بيانات غير صالحة في مبالغ السداد" }
        }
    }

    private fun serializePayload(payload: ParsedPayload): JSONObject {
        val root = JSONObject()

        root.put("currencies", JSONArray().apply {
            payload.currencies.forEach { c ->
                put(JSONObject().apply {
                    put("code", c.code)
                    put("nameAr", c.nameAr)
                    put("symbol", c.symbol)
                    put("isBase", c.isBase)
                    if (c.exchangeRateToBaseScaled != null) {
                        put("exchangeRateToBaseScaled", c.exchangeRateToBaseScaled)
                    } else {
                        put("exchangeRateToBaseScaled", JSONObject.NULL)
                    }
                    put("isActive", c.isActive)
                    put("createdAt", c.createdAt)
                })
            }
        })

        root.put("accounts", JSONArray().apply {
            payload.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("accountType", a.accountType.name)
                    put("isActive", a.isActive)
                    put("isDefault", a.isDefault)
                    put("createdAt", a.createdAt)
                })
            }
        })

        root.put("persons", JSONArray().apply {
            payload.persons.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("phone", p.phone ?: JSONObject.NULL)
                    put("notes", p.notes)
                    put("createdAt", p.createdAt)
                })
            }
        })

        root.put("debts", JSONArray().apply {
            payload.debts.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("personId", d.personId)
                    put("debtType", d.debtType.name)
                    put("originalAmount", d.originalAmount)
                    put("currencyCode", d.currencyCode)
                    put("accountId", d.accountId ?: JSONObject.NULL)
                    put("description", d.description)
                    put("date", d.date)
                    put("status", d.status.name)
                    put("createdAt", d.createdAt)
                    put("updatedAt", d.updatedAt)
                })
            }
        })

        root.put("debtPayments", JSONArray().apply {
            payload.debtPayments.forEach { dp ->
                put(JSONObject().apply {
                    put("id", dp.id)
                    put("debtId", dp.debtId)
                    put("accountId", dp.accountId ?: JSONObject.NULL)
                    put("amount", dp.amount)
                    put("paymentDate", dp.paymentDate)
                    put("description", dp.description)
                    put("isAdjustment", dp.isAdjustment)
                    put("createdAt", dp.createdAt)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            payload.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.name)
                    put("accountId", t.accountId)
                    put("personId", t.personId ?: JSONObject.NULL)
                    put("amount", t.amount)
                    put("currencyCode", t.currencyCode)
                    put("description", t.description)
                    put("notes", t.notes)
                    put("date", t.date)
                    put("createdAt", t.createdAt)
                    put("updatedAt", t.updatedAt)
                    put("linkedDebtId", t.linkedDebtId ?: JSONObject.NULL)
                    put("linkedDebtPaymentId", t.linkedDebtPaymentId ?: JSONObject.NULL)
                    put("commissionAmount", t.commissionAmount)
                    put("category", t.category)
                    put("parentTransactionId", t.parentTransactionId ?: JSONObject.NULL)
                })
            }
        })

        root.put("settings", JSONArray().apply {
            payload.settings.forEach { s ->
                put(JSONObject().apply {
                    put("key", s.key)
                    put("value", s.value)
                })
            }
        })

        return root
    }

    private fun parsePayload(root: JSONObject): ParsedPayload {
        val currencies = mutableListOf<CurrencyEntity>()
        val curArr = root.getJSONArray("currencies")
        for (i in 0 until curArr.length()) {
            val o = curArr.getJSONObject(i)
            currencies.add(
                CurrencyEntity(
                    code = o.getString("code"),
                    nameAr = o.getString("nameAr"),
                    symbol = o.getString("symbol"),
                    isBase = o.getBoolean("isBase"),
                    exchangeRateToBaseScaled = if (o.isNull("exchangeRateToBaseScaled")) null else o.getLong("exchangeRateToBaseScaled"),
                    isActive = o.optBoolean("isActive", true),
                    createdAt = o.getLong("createdAt")
                )
            )
        }

        val accounts = mutableListOf<AccountEntity>()
        val accArr = root.getJSONArray("accounts")
        for (i in 0 until accArr.length()) {
            val o = accArr.getJSONObject(i)
            accounts.add(
                AccountEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    accountType = AccountType.valueOf(o.getString("accountType")),
                    isActive = o.optBoolean("isActive", true),
                    isDefault = o.optBoolean("isDefault", false),
                    createdAt = o.getLong("createdAt")
                )
            )
        }

        val persons = mutableListOf<PersonEntity>()
        val perArr = root.getJSONArray("persons")
        for (i in 0 until perArr.length()) {
            val o = perArr.getJSONObject(i)
            persons.add(
                PersonEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    phone = if (o.isNull("phone")) null else o.getString("phone"),
                    notes = o.optString("notes", ""),
                    createdAt = o.getLong("createdAt")
                )
            )
        }

        val debts = mutableListOf<DebtEntity>()
        val debtArr = root.getJSONArray("debts")
        for (i in 0 until debtArr.length()) {
            val o = debtArr.getJSONObject(i)
            debts.add(
                DebtEntity(
                    id = o.getLong("id"),
                    personId = o.getLong("personId"),
                    debtType = DebtType.valueOf(o.getString("debtType")),
                    originalAmount = o.getLong("originalAmount"),
                    currencyCode = o.getString("currencyCode"),
                    accountId = if (o.isNull("accountId")) null else o.getLong("accountId"),
                    description = o.getString("description"),
                    date = o.getLong("date"),
                    status = DebtStatus.valueOf(o.getString("status")),
                    createdAt = o.getLong("createdAt"),
                    updatedAt = o.getLong("updatedAt")
                )
            )
        }

        val payments = mutableListOf<DebtPaymentEntity>()
        val payArr = root.getJSONArray("debtPayments")
        for (i in 0 until payArr.length()) {
            val o = payArr.getJSONObject(i)
            payments.add(
                DebtPaymentEntity(
                    id = o.getLong("id"),
                    debtId = o.getLong("debtId"),
                    accountId = if (o.isNull("accountId")) null else o.getLong("accountId"),
                    amount = o.getLong("amount"),
                    paymentDate = o.getLong("paymentDate"),
                    description = o.optString("description", ""),
                    isAdjustment = o.optBoolean("isAdjustment", false),
                    createdAt = o.getLong("createdAt")
                )
            )
        }

        val transactions = mutableListOf<TransactionEntity>()
        val txArr = root.getJSONArray("transactions")
        for (i in 0 until txArr.length()) {
            val o = txArr.getJSONObject(i)
            transactions.add(
                TransactionEntity(
                    id = o.getLong("id"),
                    type = TransactionType.valueOf(o.getString("type")),
                    accountId = o.getLong("accountId"),
                    personId = if (o.isNull("personId")) null else o.getLong("personId"),
                    amount = o.getLong("amount"),
                    currencyCode = o.getString("currencyCode"),
                    description = o.getString("description"),
                    notes = o.optString("notes", ""),
                    date = o.getLong("date"),
                    createdAt = o.getLong("createdAt"),
                    updatedAt = o.getLong("updatedAt"),
                    linkedDebtId = if (o.isNull("linkedDebtId")) null else o.getLong("linkedDebtId"),
                    linkedDebtPaymentId = if (o.isNull("linkedDebtPaymentId")) null else o.getLong("linkedDebtPaymentId"),
                    commissionAmount = o.optLong("commissionAmount", 0L),
                    category = o.optString("category", ""),
                    parentTransactionId = if (o.isNull("parentTransactionId")) null else o.optLong("parentTransactionId")
                )
            )
        }

        val settings = mutableListOf<SettingEntity>()
        val setArr = root.optJSONArray("settings")
        if (setArr != null) {
            for (i in 0 until setArr.length()) {
                val o = setArr.getJSONObject(i)
                settings.add(SettingEntity(o.getString("key"), o.getString("value")))
            }
        }

        return ParsedPayload(
            currencies = currencies,
            accounts = accounts,
            persons = persons,
            debts = debts,
            debtPayments = payments,
            transactions = transactions,
            settings = settings
        )
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
