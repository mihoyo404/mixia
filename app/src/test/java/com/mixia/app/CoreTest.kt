package com.mixia.app

import com.mixia.app.data.Crypto
import com.mixia.app.data.Csv
import com.mixia.app.data.Category
import com.mixia.app.data.sortRecords
import com.mixia.app.data.SearchRelevance
import com.mixia.app.data.UnlockBackoff
import com.mixia.app.data.AutoLockPolicy
import com.mixia.app.data.CategoryOrder
import com.mixia.app.data.HISTORY_LIMIT
import com.mixia.app.data.RecordSort
import com.mixia.app.data.BackupReminder
import com.mixia.app.data.AtomicFiles
import com.mixia.app.data.CategoryIcons
import com.mixia.app.data.ExpiryState
import com.mixia.app.data.FieldItem
import com.mixia.app.data.FieldTypes
import com.mixia.app.data.Totp
import com.mixia.app.data.VaultData
import com.mixia.app.data.VaultRecord
import com.mixia.app.data.MasterPasswordPolicy
import com.mixia.app.data.MasterPasswordHint
import com.mixia.app.data.PasswordReminderPolicy
import com.mixia.app.data.SmartPaste
import com.mixia.app.data.LimitedIO
import com.mixia.app.data.CrashSanitizer
import com.mixia.app.data.WebDavUrl
import com.mixia.app.data.BackupVersion
import com.mixia.app.data.BackupVersionDecision
import com.mixia.app.data.BackupFallback
import com.mixia.app.data.SnapshotCrypto
import com.mixia.app.data.PasswordGen
import com.mixia.app.data.OtpauthPaste
import com.mixia.app.data.SecurityAudit
import com.mixia.app.data.ReminderLogic
import com.mixia.app.data.BiometricErrors
import com.mixia.app.data.TotpEntry
import com.mixia.app.data.CloneNaming
import com.mixia.app.data.ExportNaming
import com.mixia.app.data.FieldLabels
import com.mixia.app.data.FriendlyError
import com.mixia.app.data.StorageFormat
import com.mixia.app.data.AutoBackupFiles
import com.mixia.app.data.GenHistory
import com.mixia.app.data.ClipboardClearPolicy
import com.mixia.app.data.ClipboardSensitivePolicy
import com.mixia.app.data.KeyboardVisibilityPolicy
import com.mixia.app.data.NavRestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    // RFC 4226 附录 D：secret = ASCII "12345678901234567890"
    @Test fun hotpRfc4226() {
        val secret = "12345678901234567890".toByteArray()
        val expected = listOf("755224","287082","359152","969429","338314",
            "254676","287922","162583","399871","520489")
        expected.forEachIndexed { counter, code ->
            assertEquals(code, Totp.hotp(secret, counter.toLong(), 6, "SHA1"))
        }
    }

    // RFC 6238 附录 B：SHA1，8 位
    @Test fun totpRfc6238Sha1() {
        val secret = "12345678901234567890".toByteArray()
        val cases = mapOf(
            59L to "94287082", 1111111109L to "07081804", 1111111111L to "14050471",
            1234567890L to "89005924", 2000000000L to "69279037", 20000000000L to "65353130"
        )
        cases.forEach { (t, code) ->
            assertEquals(code, Totp.hotp(secret, t / 30, 8, "SHA1"))
        }
    }

    // RFC 6238 SHA256 / SHA512（密钥长度不同）
    @Test fun totpRfc6238Sha256Sha512() {
        val s256 = "12345678901234567890123456789012".toByteArray()
        assertEquals("46119246", Totp.hotp(s256, 59 / 30, 8, "SHA256"))
        assertEquals("68084774", Totp.hotp(s256, 1111111109 / 30, 8, "SHA256"))
        val s512 = "1234567890123456789012345678901234567890123456789012345678901234".toByteArray()
        assertEquals("90693936", Totp.hotp(s512, 59 / 30, 8, "SHA512"))
        assertEquals("25091201", Totp.hotp(s512, 1111111109 / 30, 8, "SHA512"))
    }

    @Test fun base32AndOtpauth() {
        // "12345678901234567890" 的 Base32
        val entry = Totp.parseOtpauth(
            "otpauth://totp/GitHub:du?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=GitHub&digits=6&period=30"
        )
        assertEquals("GitHub", entry.issuer)
        assertEquals("du", entry.account)
        assertEquals("287082", Totp.code(entry.secret, 6, 30, "SHA1", 30_000L))
    }

    @Test fun cryptoRoundTripAndWrongPassword() {
        val plain = """{"hello":"密匣"}"""
        val (bytes, _) = Crypto.encryptVault(plain, "correct horse".toCharArray())
        val (out, _) = Crypto.decryptVault(bytes, "correct horse".toCharArray())
        assertEquals(plain, out)
        assertThrows(Crypto.WrongPassword::class.java) {
            Crypto.decryptVault(bytes, "wrong".toCharArray())
        }
    }

    @Test fun csvBitwardenImport() {
        val csv = "folder,favorite,type,name,notes,fields,reprompt,login_uri,login_username,login_password,login_totp\n" +
            ",,login,GitHub,备注,,,https://github.com,du,secret123,\n"
        val records = Csv.importInto(VaultData(), csv.toByteArray(Charsets.UTF_8)).records
        assertEquals(1, records.size)
        assertEquals("GitHub", records[0].title)
        assertEquals("du", records[0].firstField(FieldTypes.USERNAME)?.value)
        assertEquals("secret123", records[0].firstField(FieldTypes.PASSWORD)?.value)
    }

    @Test fun extraFieldsJsonRoundTrip() {
        val data = VaultData()
        data.records.add(VaultRecord(
            title = "银行",
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "du"),
                FieldItem.of(FieldTypes.PASSWORD, "密码", "pw"),
                FieldItem.of(FieldTypes.TEXT, "手机号", "13800000000"),
                FieldItem.of(FieldTypes.TEXT, "身份证", "110101199001011234").copy(secret = true),
                FieldItem.of(FieldTypes.TEXT, "密保答案", "小,明\"老师\"").copy(secret = true)
            )
        ))
        val restored = VaultData.fromJsonString(data.toJsonString())
        assertEquals(1, restored.records.size)
        val fields = restored.records[0].fields
        assertEquals(5, fields.size)
        assertEquals(FieldTypes.TEXT, fields[2].type)
        assertEquals("手机号", fields[2].label)
        assertEquals("13800000000", fields[2].value)
        assertFalse(fields[2].secret)
        assertEquals("110101199001011234", fields[3].value)
        assertTrue(fields[3].secret)
        assertEquals("小,明\"老师\"", fields[4].value)
    }

    @Test fun recordTotpParamsRoundTrip() {
        val data = VaultData()
        data.records.add(VaultRecord(
            title = "GitHub",
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "du"),
                FieldItem(type = FieldTypes.TOTP, label = "二次验证",
                    value = "JBSWY3DPEHPK3PXP", secret = true,
                    totpDigits = 8, totpPeriod = 60, totpAlgorithm = "SHA256")
            )
        ))
        val restored = VaultData.fromJsonString(data.toJsonString())
        val totp = restored.records[0].firstField(FieldTypes.TOTP)!!
        assertEquals(8, totp.totpDigits)
        assertEquals(60, totp.totpPeriod)
        assertEquals("SHA256", totp.totpAlgorithm)
        // CSV 往返也保留参数
        val imported = Csv.importInto(VaultData(), Csv.export(restored.records).toByteArray(Charsets.UTF_8)).records
        val importedTotp = imported[0].firstField(FieldTypes.TOTP)!!
        assertEquals(8, importedTotp.totpDigits)
        assertEquals(60, importedTotp.totpPeriod)
        assertEquals("SHA256", importedTotp.totpAlgorithm)
    }

    @Test fun extraFieldsCsvRoundTrip() {
        val rec = VaultRecord(
            title = "邮箱",
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "du@example.com"),
                FieldItem.of(FieldTypes.PASSWORD, "密码", "pw"),
                FieldItem.of(FieldTypes.TEXT, "恢复码", "ABCD-1234").copy(secret = true),
                FieldItem.of(FieldTypes.TEXT, "会员号", "VIP,001")
            )
        )
        val csv = Csv.export(listOf(rec))
        val imported = Csv.importInto(VaultData(), csv.toByteArray(Charsets.UTF_8)).records
        assertEquals(1, imported.size)
        assertEquals(4, imported[0].fields.size)
        assertEquals("恢复码", imported[0].fields[2].label)
        assertEquals("ABCD-1234", imported[0].fields[2].value)
        assertTrue(imported[0].fields[2].secret)
        assertEquals("VIP,001", imported[0].fields[3].value)
    }

    // ---------- v0.4 字段模型 ----------

    @Test fun oldDataVersionRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            VaultData.fromJsonString("""{"version":1,"records":[]}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            VaultData.fromJsonString("""{"records":[]}""")
        }
    }

    @Test fun fieldsJsonRoundTripWithCategoryAndExpiry() {
        val data = VaultData()
        val rec = VaultRecord(
            title = "临时链接", categoryId = "cat_work",
            expiresAt = 1893456000000L, remindDaysBefore = 7,
            lastUsedAt = 456,
            fields = mutableListOf(
                FieldItem.of(FieldTypes.URL, "链接", "https://example.com/a?b=1"),
                FieldItem.of(FieldTypes.PASSWORD, "访问密码", "s3cret"),
                FieldItem.of(FieldTypes.USERNAME, "备用账号", "du2"),
                FieldItem.of(FieldTypes.USERNAME, "账号", "du")
            )
        )
        data.records.add(rec)
        val restored = VaultData.fromJsonString(data.toJsonString())
        val r = restored.records[0]
        // 字段顺序（含同类型多个）完整保留
        assertEquals(listOf("链接", "访问密码", "备用账号", "账号"),
            r.fields.map { it.label })
        assertEquals("cat_work", r.categoryId)
        assertEquals(1893456000000L, r.expiresAt)
        assertEquals(7, r.remindDaysBefore)
        assertEquals(456L, r.lastUsedAt)
        assertEquals(6, restored.categories.size)
    }

    @Test fun categoryDeleteMovesRecordsToUncategorized() {
        val data = VaultData()
        data.records.add(VaultRecord(title = "A", categoryId = "cat_social"))
        data.records.add(VaultRecord(title = "B", categoryId = "cat_work"))
        data.deleteCategory("cat_social")
        assertEquals("", data.records[0].categoryId)
        assertEquals("cat_work", data.records[1].categoryId)
        assertEquals(5, data.categories.size)
        // 按名称找/建分类
        assertEquals("cat_finance", data.categoryIdForName("金融"))
        val created = data.categoryIdForName("旅行")
        assertTrue(created.isNotBlank())
        assertEquals(created, data.categoryIdForName("旅行"))
        assertEquals("", data.categoryIdForName("未分类"))
    }

    @Test fun expiryStateAndDaysLeft() {
        // 按本地日历日：今天到期=0、明天=1、昨天=-1（81 边界修正）
        fun at(dayOffset: Int, hour: Int): Long {
            val cal = java.util.Calendar.getInstance()
            cal.add(java.util.Calendar.DAY_OF_YEAR, dayOffset)
            cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
            cal.set(java.util.Calendar.MINUTE, 0)
            cal.set(java.util.Calendar.SECOND, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        val now = at(0, 12)
        assertEquals(ExpiryState.NONE, VaultRecord().expiryState(now))
        val ok = VaultRecord(expiresAt = at(30, 23), remindDaysBefore = 3)
        assertEquals(ExpiryState.OK, ok.expiryState(now))
        assertEquals(30L, ok.daysLeft(now))
        val expiring = VaultRecord(expiresAt = at(2, 23), remindDaysBefore = 3)
        assertEquals(ExpiryState.EXPIRING, expiring.expiryState(now))
        assertEquals(2L, expiring.daysLeft(now))
        val tomorrow = VaultRecord(expiresAt = at(1, 1), remindDaysBefore = 3)
        assertEquals(1L, tomorrow.daysLeft(now))
        val today = VaultRecord(expiresAt = at(0, 23), remindDaysBefore = 0)
        assertEquals(ExpiryState.EXPIRING, today.expiryState(now))
        assertEquals(0L, today.daysLeft(now))
        val expired = VaultRecord(expiresAt = at(-2, 23), remindDaysBefore = 3)
        assertEquals(ExpiryState.EXPIRED, expired.expiryState(now))
        assertEquals(-2L, expired.daysLeft(now))
        val justExpired = VaultRecord(expiresAt = now - 60_000)
        assertEquals(ExpiryState.EXPIRED, justExpired.expiryState(now))
        assertEquals(0L, justExpired.daysLeft(now))
    }

    @Test fun csvFieldsRoundTrip() {
        val data = VaultData()
        val rec = VaultRecord(
            title = "邮箱", categoryId = "cat_finance",
            expiresAt = 1893456000000L, remindDaysBefore = 5, favorite = true,
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "du@example.com"),
                FieldItem.of(FieldTypes.PASSWORD, "密码", "pw,1"),
                FieldItem.of(FieldTypes.TEXT, "恢复码", "ABCD-1234").copy(secret = true),
                FieldItem(type = FieldTypes.TOTP, label = "二次验证",
                    value = "JBSWY3DPEHPK3PXP", secret = true,
                    totpDigits = 8, totpPeriod = 60, totpAlgorithm = "SHA256")
            )
        )
        val csv = Csv.export(listOf(rec), data.categories)
        val imported = Csv.importInto(data, csv.toByteArray(Charsets.UTF_8)).records
        assertEquals(1, imported.size)
        val r = imported[0]
        assertEquals("cat_finance", r.categoryId)
        assertEquals(1893456000000L, r.expiresAt)
        assertEquals(5, r.remindDaysBefore)
        assertTrue(r.favorite)
        assertEquals(listOf("username", "password", "text", "totp"),
            r.fields.map { it.type })
        assertEquals("pw,1", r.fields[1].value)
        assertEquals(8, r.fields[3].totpDigits)
        assertEquals("SHA256", r.fields[3].totpAlgorithm)
    }

    @Test fun csvBitwardenFieldsImportToFields() {
        val csv = "folder,favorite,type,name,notes,fields,reprompt,login_uri,login_username,login_password,login_totp\n" +
            "社交,,login,GitHub,备注,恢复码: ABCD,,https://github.com,du,secret123,otpauth://totp/GitHub:du?secret=JBSWY3DPEHPK3PXP\n"
        val records = Csv.importInto(VaultData(), csv.toByteArray(Charsets.UTF_8)).records
        assertEquals(1, records.size)
        val r = records[0]
        assertEquals("du", r.firstField(FieldTypes.USERNAME)?.value)
        val totp = r.firstField(FieldTypes.TOTP)
        assertEquals("JBSWY3DPEHPK3PXP", totp?.value)
        assertEquals("ABCD", r.fields.last().value)
    }

    @Test fun searchMatchesAllFields() {
        val rec = VaultRecord(
            title = "银行", categoryId = "cat_finance",
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "du"),
                FieldItem.of(FieldTypes.TEXT, "手机号", "13800000000")
            )
        )
        assertTrue(rec.matchesQuery("13800"))
        assertTrue(rec.matchesQuery("手机号"))
        assertTrue(rec.matchesQuery("金融", "金融"))
        assertFalse(rec.matchesQuery("不存在"))
    }

    @Test fun categoryIconCustom() {
        assertEquals("🏷️", CategoryIcons.normalize(""))
        // 自定义 emoji / 文字原样保留
        assertEquals("🦊", CategoryIcons.normalize("🦊"))
        assertEquals("银", CategoryIcons.normalize("银"))
        assertEquals("B站", CategoryIcons.normalize("B站"))
        // 自定义图片/矢量图标原样保留，并随分类 JSON 往返
        assertEquals("img:aGVsbG8=", CategoryIcons.normalize("img:aGVsbG8="))
        assertEquals("svg:PHN2Zz48L3N2Zz4=",
            CategoryIcons.normalize("svg:PHN2Zz48L3N2Zz4="))
        assertTrue(CategoryIcons.isCustom("img:aGVsbG8="))
        assertFalse(CategoryIcons.isCustom("🦊"))
        val cat = Category.fromJson(
            Category(name = "自定义", icon = "img:aGVsbG8=").toJson())
        assertEquals("img:aGVsbG8=", cat.icon)
    }

    @Test fun unlockBackoffWaits() {
        assertEquals(0L, UnlockBackoff.waitSeconds(0))
        assertEquals(0L, UnlockBackoff.waitSeconds(4))
        assertEquals(30L, UnlockBackoff.waitSeconds(5))
        assertEquals(60L, UnlockBackoff.waitSeconds(6))
        assertEquals(120L, UnlockBackoff.waitSeconds(7))
        assertEquals(240L, UnlockBackoff.waitSeconds(8))
        assertEquals(300L, UnlockBackoff.waitSeconds(9))
        assertEquals(300L, UnlockBackoff.waitSeconds(100))
    }

    @Test fun backupReminderLogic() {
        val day = 24L * 3600 * 1000
        val now = 100 * day
        assertTrue(BackupReminder.shouldRemind(0, 0, now))
        assertFalse(BackupReminder.shouldRemind(now - 29 * day, 0, now))
        assertTrue(BackupReminder.shouldRemind(now - 30 * day, 0, now))
        // 关闭后 7 天内不再提醒
        assertFalse(BackupReminder.shouldRemind(0, now - 6 * day, now))
        assertTrue(BackupReminder.shouldRemind(0, now - 7 * day, now))
    }

    @Test fun trashSoftDeleteRestoreAndPurge() {
        val day = 24L * 3600 * 1000
        val now = 1000 * day
        val data = VaultData()
        val rec = VaultRecord(title = "微信")
        data.records.add(rec)
        assertTrue(data.moveToTrash(rec.id, now))
        assertEquals(0, data.records.size)
        assertEquals(1, data.trash.size)
        // 29 天不清理，31 天清理
        assertEquals(0, data.purgeExpiredTrash(now + 29 * day))
        assertEquals(1, data.trash.size)
        assertEquals(1, data.purgeExpiredTrash(now + 31 * day))
        assertEquals(0, data.trash.size)
        // 恢复
        val rec2 = VaultRecord(title = "银行")
        data.records.add(rec2)
        data.moveToTrash(rec2.id, now)
        assertTrue(data.restoreFromTrash(rec2.id))
        assertEquals(1, data.records.size)
        assertEquals(0L, data.records[0].deletedAt)
        // 回收站随 JSON 往返
        data.moveToTrash(rec2.id, now)
        val restored = VaultData.fromJsonString(data.toJsonString())
        assertEquals(1, restored.trash.size)
        assertEquals("银行", restored.trash[0].title)
        assertEquals(now, restored.trash[0].deletedAt)
    }

    @Test fun atomicWriteKeepsBackup() {
        val dir = java.nio.file.Files.createTempDirectory("mixia-test").toFile()
        try {
            val file = java.io.File(dir, "vault.mbx")
            AtomicFiles.writeAtomic(file, "v1".toByteArray())
            assertEquals("v1", file.readText())
            assertFalse(AtomicFiles.backupOf(file).exists())
            AtomicFiles.writeAtomic(file, "v2".toByteArray())
            assertEquals("v2", file.readText())
            assertEquals("v1", AtomicFiles.backupOf(file).readText())
            AtomicFiles.writeAtomic(file, "v3".toByteArray())
            assertEquals("v2", AtomicFiles.backupOf(file).readText())
            assertFalse(java.io.File(dir, "vault.mbx.tmp").exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun snapshotRotationKeepsFive() {
        val dir = java.nio.file.Files.createTempDirectory("mixia-snap").toFile()
        try {
            for (i in 1..7) {
                assertTrue(AtomicFiles.saveSnapshot(
                    dir, "data$i".toByteArray(), "hash%04d".format(i),
                    now = 1000L + i))
            }
            val snaps = AtomicFiles.listSnapshots(dir)
            assertEquals(5, snaps.size)
            assertTrue(snaps.first().name.contains("hash0007"))
            assertTrue(snaps.last().name.contains("hash0003"))
            // 内容相同不重复存
            assertFalse(AtomicFiles.saveSnapshot(
                dir, "data7".toByteArray(), "hash0007", now = 2000L))
            assertEquals(5, AtomicFiles.listSnapshots(dir).size)
            // 轮换纯逻辑
            assertEquals(listOf("snap-1-a.mbx"),
                AtomicFiles.snapshotsToPrune(
                    (1..6).map { "snap-$it-a.mbx" }, keep = 5))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun recordSorting() {
        val a = VaultRecord(title = "Bravo", createdAt = 100,
            updatedAt = 300, lastUsedAt = 0, expiresAt = 0)
        val b = VaultRecord(title = "alpha", createdAt = 300,
            updatedAt = 100, lastUsedAt = 500, expiresAt = 9000)
        val c = VaultRecord(title = "Charlie", createdAt = 200,
            updatedAt = 200, lastUsedAt = 0, expiresAt = 5000)
        val list = listOf(a, b, c)
        // 最近使用只看使用时间，没用过按创建时间：编辑不霸榜
        assertEquals(listOf(b, c, a), sortRecords(list, RecordSort.RECENT))
        assertEquals(listOf(b, a, c), sortRecords(list, RecordSort.NAME))
        assertEquals(listOf(b, c, a), sortRecords(list, RecordSort.CREATED))
        // 过期：有过期的在前且早到期优先，无过期最后
        assertEquals(listOf(c, b, a), sortRecords(list, RecordSort.EXPIRY))
    }

    @Test fun searchRelevanceTiers() {
        fun rec(title: String, user: String = "", cat: String = "") =
            VaultRecord(title = title, categoryId = cat,
                fields = mutableListOf(
                    FieldItem.of(FieldTypes.USERNAME, "账号", user)))
        val exact = rec("微信")
        val prefix = rec("微信支付")
        val contains = rec("我的微信号")
        val pinyin = rec("微聊", user = "x")
        val category = rec("银行卡", cat = "微信相关")
        val field = rec("支付宝", user = "weixin_du")
        // 完全 > 前缀 > 包含/拼音首字母 > 分类 > 字段
        assertEquals(SearchRelevance.TIER_TITLE_EXACT,
            SearchRelevance.tier(exact, "微信", titlePinyin = "wx"))
        assertEquals(SearchRelevance.TIER_TITLE_PREFIX,
            SearchRelevance.tier(prefix, "微信", titlePinyin = "wxzf"))
        assertEquals(SearchRelevance.TIER_TITLE_CONTAINS,
            SearchRelevance.tier(contains, "微信", titlePinyin = "wdwxh"))
        assertEquals(SearchRelevance.TIER_TITLE_CONTAINS,
            SearchRelevance.tier(pinyin, "wl", titlePinyin = "wl"))
        assertEquals(SearchRelevance.TIER_CATEGORY,
            SearchRelevance.tier(category, "微信",
                categoryName = "微信相关", categoryPinyin = "wxxg"))
        assertEquals(SearchRelevance.TIER_FIELD,
            SearchRelevance.tier(field, "weixin"))
        // 大小写与首尾空白与现有搜索一致
        assertEquals(SearchRelevance.TIER_TITLE_EXACT,
            SearchRelevance.tier(rec("GitHub"), "  github "))
        assertEquals(SearchRelevance.TIER_TITLE_PREFIX,
            SearchRelevance.tier(rec("GitHub小号"), "GIT"))
        // 多关键词取最差一档
        assertEquals(SearchRelevance.TIER_FIELD,
            SearchRelevance.tier(rec("微信", user = "du"), "微信 du"))
    }

    @Test fun searchRelevanceSortKeepsUserSortWithinTier() {
        // 同为标题包含档：最近使用的在前（用户排序），
        // 但标题完全命中的排到最前，哪怕最近没用过
        val containsRecent = VaultRecord(title = "我的微信",
            createdAt = 100, lastUsedAt = 9000)
        val containsOld = VaultRecord(title = "旧微信",
            createdAt = 100, lastUsedAt = 1000)
        val exactUnused = VaultRecord(title = "微信",
            createdAt = 100, lastUsedAt = 0)
        val list = listOf(containsOld, exactUnused, containsRecent)
        assertEquals(listOf(exactUnused, containsRecent, containsOld),
            SearchRelevance.sortResults(list, "微信", RecordSort.RECENT))
        // 不搜索时与用户排序完全一致
        assertEquals(sortRecords(list, RecordSort.RECENT),
            SearchRelevance.sortResults(list, "  ", RecordSort.RECENT))
        assertEquals(sortRecords(list, RecordSort.NAME),
            SearchRelevance.sortResults(list, "", RecordSort.NAME))
    }

    @Test fun searchRelevanceIgnoresSecretValuesByDefault() {
        // 保密值与搜索词相同也不能把档位抬高（防靠排序试探）
        val secretHit = VaultRecord(title = "银行",
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "du"),
                FieldItem.of(FieldTypes.PASSWORD, "密码", "du")))
        assertEquals(SearchRelevance.TIER_FIELD,
            SearchRelevance.tier(secretHit, "du"))
        val onlySecret = VaultRecord(title = "银行",
            fields = mutableListOf(
                FieldItem.of(FieldTypes.PASSWORD, "密码", "hunter2")))
        assertEquals(SearchRelevance.TIER_NONE,
            SearchRelevance.tier(onlySecret, "hunter2"))
        // 含保密搜索打开后才按字段档计
        assertEquals(SearchRelevance.TIER_FIELD,
            SearchRelevance.tier(onlySecret, "hunter2",
                includeSecretValues = true))
    }

    @Test fun autoLockSevenTiersSeconds() {
        // 7 档秒制：立即/30秒/1/3/5/15分钟/永不
        assertEquals(listOf(-1, 30, 60, 180, 300, 900, 0),
            AutoLockPolicy.options)
        assertEquals("立即", AutoLockPolicy.label(-1))
        assertEquals("30秒", AutoLockPolicy.label(30))
        assertEquals("1分钟", AutoLockPolicy.label(60))
        assertEquals("15分钟", AutoLockPolicy.label(900))
        assertEquals("永不", AutoLockPolicy.label(0))
        // 立即：切后台任意时长都锁；永不：不锁；定时：未到免验证、超时锁
        assertTrue(AutoLockPolicy.shouldLockAfterBackground(-1, 0))
        assertFalse(AutoLockPolicy.shouldLockAfterBackground(0, Long.MAX_VALUE / 2))
        assertFalse(AutoLockPolicy.shouldLockAfterBackground(30, 30_000L))
        assertTrue(AutoLockPolicy.shouldLockAfterBackground(30, 30_001L))
        assertFalse(AutoLockPolicy.shouldLockAfterBackground(300, 5 * 60_000L))
        assertTrue(AutoLockPolicy.shouldLockAfterBackground(300, 5 * 60_000L + 1))
        // 前台闲置：立即/30秒档都至少 1 分钟，永不档不锁
        assertEquals(60_000L, AutoLockPolicy.foregroundIdleLimitMs(-1))
        assertEquals(60_000L, AutoLockPolicy.foregroundIdleLimitMs(30))
        assertEquals(180_000L, AutoLockPolicy.foregroundIdleLimitMs(180))
        assertFalse(AutoLockPolicy.shouldLockAfterForegroundIdle(0, Long.MAX_VALUE / 2))
    }

    @Test fun externalJumpReturnExemptWithinGrace() {
        // 应用内主动外部跳转（打开链接/分享/选文件）：豁免窗口内
        // 回来免验证，哪怕超过自动锁宽限（30 秒档去浏览器 1 分钟）
        assertFalse(AutoLockPolicy.shouldLockOnReturn(
            30, backgroundElapsedMs = 60_000L,
            externalJumpElapsedMs = 60_000L))
        // 立即档外部跳转 2 分钟内免验证，超时按立即档锁
        assertFalse(AutoLockPolicy.shouldLockOnReturn(
            -1, backgroundElapsedMs = 60_000L,
            externalJumpElapsedMs = 60_000L))
        assertTrue(AutoLockPolicy.shouldLockOnReturn(
            -1, backgroundElapsedMs = 180_000L,
            externalJumpElapsedMs = 180_000L))
        // 宽限档位长于 2 分钟时豁免与宽限一致（15 分钟档 10 分钟回来）
        assertEquals(900_000L, AutoLockPolicy.externalJumpExemptMs(900))
        assertFalse(AutoLockPolicy.shouldLockOnReturn(
            900, backgroundElapsedMs = 600_000L,
            externalJumpElapsedMs = 600_000L))
        // 普通切后台（回主页/切其他应用，无外部跳转标记）按档位：
        // 未超时免验证、超时锁，立即档立刻锁
        assertFalse(AutoLockPolicy.shouldLockOnReturn(
            300, backgroundElapsedMs = 60_000L,
            externalJumpElapsedMs = null))
        assertTrue(AutoLockPolicy.shouldLockOnReturn(
            300, backgroundElapsedMs = 300_001L,
            externalJumpElapsedMs = null))
        assertTrue(AutoLockPolicy.shouldLockOnReturn(
            -1, backgroundElapsedMs = 0L, externalJumpElapsedMs = null))
        // 外部跳转超过豁免窗口且超过宽限：锁
        assertTrue(AutoLockPolicy.shouldLockOnReturn(
            30, backgroundElapsedMs = 180_000L,
            externalJumpElapsedMs = 180_000L))
        // 永不档任何情况不锁
        assertFalse(AutoLockPolicy.shouldLockOnReturn(
            0, backgroundElapsedMs = Long.MAX_VALUE / 2,
            externalJumpElapsedMs = null))
    }

    @Test fun backgroundDeadlineAndAlarmLock() {
        val bg = 1_000_000L
        // 定时档：截止 = 切后台 + 档位；未切后台/永不档无截止
        assertEquals(bg + 300_000L, AutoLockPolicy
            .backgroundDeadlineElapsed(300, bg, 0))
        assertEquals(null, AutoLockPolicy
            .backgroundDeadlineElapsed(300, 0, 0))
        assertEquals(null, AutoLockPolicy
            .backgroundDeadlineElapsed(0, bg, 0))
        // 立即档无外部跳转：切后台即截止
        assertEquals(bg, AutoLockPolicy
            .backgroundDeadlineElapsed(-1, bg, 0))
        // 外部跳转豁免取大：30 秒档豁免 2 分钟，截止按豁免；
        // 15 分钟档豁免与档位一致，不提前
        assertEquals(bg + 120_000L, AutoLockPolicy
            .backgroundDeadlineElapsed(30, bg, bg))
        assertEquals(bg + 900_000L, AutoLockPolicy
            .backgroundDeadlineElapsed(900, bg, bg))
        // 立即档外部跳转：2 分钟豁免结束才截止
        assertEquals(bg + 120_000L, AutoLockPolicy
            .backgroundDeadlineElapsed(-1, bg, bg))
        // 闹钟判定：到点锁、未到不锁、永不不锁
        assertTrue(AutoLockPolicy.shouldLockAtAlarm(
            300, bg + 300_000L, bg, 0, foreground = false,
            skipLockCheck = false))
        assertFalse(AutoLockPolicy.shouldLockAtAlarm(
            300, bg + 299_999L, bg, 0, foreground = false,
            skipLockCheck = false))
        assertFalse(AutoLockPolicy.shouldLockAtAlarm(
            0, bg + 999_999_999L, bg, 0, foreground = false,
            skipLockCheck = false))
        // 豁免窗口内闹钟（旧闹钟/改档位）不锁，豁免结束锁
        assertFalse(AutoLockPolicy.shouldLockAtAlarm(
            30, bg + 60_000L, bg, bg, foreground = false,
            skipLockCheck = false))
        assertTrue(AutoLockPolicy.shouldLockAtAlarm(
            30, bg + 120_000L, bg, bg, foreground = false,
            skipLockCheck = false))
        // 迟到闹钟撞上回前台：绝不锁正在用的会话
        assertFalse(AutoLockPolicy.shouldLockAtAlarm(
            30, bg + 999_999L, 0, 0, foreground = true,
            skipLockCheck = false))
        assertFalse(AutoLockPolicy.shouldLockAtAlarm(
            30, bg + 999_999L, bg, 0, foreground = true,
            skipLockCheck = false))
        // 配置变化重建窗口不锁
        assertFalse(AutoLockPolicy.shouldLockAtAlarm(
            -1, bg, bg, 0, foreground = false, skipLockCheck = true))
    }

    @Test fun watchdogAndNotificationTimeout() {
        val bg = 1_000_000L
        // 后台有截止：下一次复查就是截止时刻（已过期立刻触发），
        // 与通知开关无关（锁定不依赖通知）
        assertEquals(300_000L, AutoLockPolicy.nextCheckDelayMs(
            300, bg, bg, 0, bg, notificationWouldShow = false))
        assertEquals(0L, AutoLockPolicy.nextCheckDelayMs(
            300, bg + 400_000L, bg, 0, bg,
            notificationWouldShow = true))
        // 永不档后台：通知会显示才排看门狗，关了不排省电
        assertEquals(AutoLockPolicy.WATCHDOG_MS,
            AutoLockPolicy.nextCheckDelayMs(
                0, bg, bg, 0, bg, notificationWouldShow = true))
        assertEquals(null, AutoLockPolicy.nextCheckDelayMs(
            0, bg, bg, 0, bg, notificationWouldShow = false))
        // 前台：闲置上限与看门狗取小（立即/30秒档 1 分钟，
        // 15 分钟档封顶看门狗 10 分钟，永不档看门狗）
        assertEquals(60_000L, AutoLockPolicy.nextCheckDelayMs(
            -1, bg, 0, 0, bg, notificationWouldShow = true))
        assertEquals(60_000L, AutoLockPolicy.nextCheckDelayMs(
            30, bg, 0, 0, bg, notificationWouldShow = true))
        assertEquals(AutoLockPolicy.WATCHDOG_MS,
            AutoLockPolicy.nextCheckDelayMs(
                900, bg, 0, 0, bg, notificationWouldShow = true))
        assertEquals(AutoLockPolicy.WATCHDOG_MS,
            AutoLockPolicy.nextCheckDelayMs(
                0, bg, 0, 0, bg, notificationWouldShow = true))
        // 前台通知关：不排看门狗
        assertEquals(null, AutoLockPolicy.nextCheckDelayMs(
            300, bg, 0, 0, bg, notificationWouldShow = false))
        // 通知超时：后台与截止对齐 +30 秒；永不档看门狗+5 分钟，
        // 进程被杀残留有上限、绝不无限挂着
        assertEquals(330_000L, AutoLockPolicy.notificationTimeoutMs(
            300, bg, bg, 0, bg))
        assertEquals(150_000L, AutoLockPolicy.notificationTimeoutMs(
            30, bg, bg, bg, bg)) // 外部跳转豁免 2 分钟 +30 秒
        assertEquals(AutoLockPolicy.WATCHDOG_MS + 300_000L,
            AutoLockPolicy.notificationTimeoutMs(0, bg, bg, 0, bg))
        assertEquals(360_000L, AutoLockPolicy.notificationTimeoutMs(
            -1, bg, 0, 0, bg)) // 前台立即档：1 分钟复查 +5 分钟
    }

    @Test fun categoryOrderMoveVisibleNeighbor() {
        val a = Category(id = "a", name = "A")
        val b = Category(id = "b", name = "B")
        val c = Category(id = "c", name = "C")
        val list = mutableListOf(a, b, c)
        assertTrue(CategoryOrder.move(list, "b", -1))
        assertEquals(listOf("b", "a", "c"), list.map { it.id })
        assertFalse(CategoryOrder.move(list, "b", -1))
        assertFalse(CategoryOrder.canMove(list, "c", 1))
        // 过滤只看 a/c：c 上移与 a 换位，跳过隐藏的 b
        val visible = setOf("a", "c")
        assertTrue(CategoryOrder.canMove(list, "c", -1, visible))
        assertTrue(CategoryOrder.move(list, "c", -1, visible))
        assertEquals(listOf("b", "c", "a"), list.map { it.id })
        assertFalse(CategoryOrder.canMove(list, "c", -1, visible))
    }

    private fun recordWithPassword(pw: String) = VaultRecord(
        title = "微信", fields = mutableListOf(
            FieldItem.of(FieldTypes.USERNAME, "账号", "du"),
            FieldItem.of(FieldTypes.PASSWORD, "密码", pw)))

    @Test fun historyAddedOnEditOnlyWhenChanged() {
        val data = VaultData()
        val rec = recordWithPassword("old-pass")
        data.records.add(rec)
        // 内容没变：不产生历史
        val same = rec.deepCopy()
        assertFalse(data.applyEdit(same, historyEnabled = true, now = 1000))
        assertTrue(data.records[0].history.isEmpty())
        // 改了密码：旧版本入历史
        val edited = data.records[0].deepCopy().apply {
            fields[1] = fields[1].copy(value = "new-pass")
        }
        assertTrue(data.applyEdit(edited, historyEnabled = true, now = 2000))
        val stored = data.records[0]
        assertEquals(1, stored.history.size)
        assertEquals(2000L, stored.history[0].savedAt)
        assertEquals("old-pass",
            stored.history[0].fields[1].value)
        assertEquals("new-pass", stored.fields[1].value)
        // 关闭历史：修改不再新增，已有历史保留
        val edited2 = stored.deepCopy().apply {
            fields[1] = fields[1].copy(value = "third")
        }
        assertFalse(data.applyEdit(edited2, historyEnabled = false, now = 3000))
        assertEquals(1, data.records[0].history.size)
    }

    @Test fun historyCapEvictsOldest() {
        val data = VaultData()
        data.records.add(recordWithPassword("p0"))
        repeat(HISTORY_LIMIT + 5) { i ->
            val edited = data.records[0].deepCopy().apply {
                fields[1] = fields[1].copy(value = "p${i + 1}")
            }
            data.applyEdit(edited, historyEnabled = true, now = 1000L + i)
        }
        val history = data.records[0].history
        assertEquals(HISTORY_LIMIT, history.size)
        // 最旧的 p0..p4 被淘汰，剩下 p5..p24
        assertEquals("p5", history.first().fields[1].value)
        assertEquals("p24", history.last().fields[1].value)
    }

    @Test fun historyRestoreDeleteClear() {
        val data = VaultData()
        data.records.add(recordWithPassword("v1"))
        val edited = data.records[0].deepCopy().apply {
            title = "微信小号"
            fields[1] = fields[1].copy(value = "v2")
        }
        data.applyEdit(edited, historyEnabled = true, now = 2000)
        val rec = data.records[0]
        val entryId = rec.history[0].id
        // 恢复旧版本：当前状态（v2）先入历史
        assertTrue(rec.restoreHistory(entryId, keepCurrent = true, now = 3000))
        assertEquals("微信", rec.title)
        assertEquals("v1", rec.fields[1].value)
        assertEquals(2, rec.history.size)
        assertEquals("v2", rec.history.last().fields[1].value)
        // 删单条
        assertTrue(rec.deleteHistory(entryId))
        assertEquals(1, rec.history.size)
        assertFalse(rec.deleteHistory("不存在"))
        // 清空全部（含回收站）
        data.moveToTrash(rec.id, now = 4000)
        assertEquals(1, data.clearAllHistory())
        assertTrue(data.trash[0].history.isEmpty())
        assertEquals(0, data.clearAllHistory())
    }

    @Test fun historyChangeSummary() {
        val data = VaultData()
        data.records.add(recordWithPassword("old"))
        val edited = data.records[0].deepCopy().apply {
            fields[1] = fields[1].copy(value = "new")
            fields.add(FieldItem.of(FieldTypes.URL, "链接", "https://x.com"))
        }
        data.applyEdit(edited, historyEnabled = true, now = 2000)
        val rec = data.records[0]
        val summary = rec.history[0].changeSummaryTo(rec.snapshot(2000))
        assertTrue(summary, summary.contains("修改「密码」"))
        assertTrue(summary, summary.contains("新增「链接」"))
        // 摘要不露值
        assertFalse(summary.contains("old"))
        assertFalse(summary.contains("new"))
    }

    @Test fun historyJsonRoundTripAndCsvExcludesHistory() {
        val data = VaultData()
        data.records.add(recordWithPassword("old-secret"))
        val edited = data.records[0].deepCopy().apply {
            fields[1] = fields[1].copy(value = "new-secret")
        }
        data.applyEdit(edited, historyEnabled = true, now = 2000)
        // 加密保险箱 JSON 往返带历史
        val restored = VaultData.fromJsonString(data.toJsonString())
        assertEquals(1, restored.records[0].history.size)
        assertEquals("old-secret",
            restored.records[0].history[0].fields[1].value)
        // 明文 CSV 不带历史：旧密码不应出现在导出里
        val csv = Csv.export(data.records, data.categories)
        assertTrue(csv.contains("new-secret"))
        assertFalse(csv.contains("old-secret"))
        // 旧数据无 history 键兼容
        val noHistory = VaultData.fromJsonString(
            """{"version":2,"records":[{"id":"r1","title":"旧","fields":[]}]}""")
        assertTrue(noHistory.records[0].history.isEmpty())
    }

    @Test fun cryptoHeaderValidation() {
        val (bytes, _) = Crypto.encryptVault("hello", "password1".toCharArray())
        Crypto.validateHeader(bytes) // 合法文件不抛
        assertTrue(Crypto.isParseableHeader(bytes))
        assertFalse(Crypto.isParseableHeader("not json".toByteArray()))
        assertFalse(Crypto.isParseableHeader(
            """{"magic":"MIXIA2","iterations":99999999,"salt":"AA==","iv":"AA==","data":"AA=="}"""
                .toByteArray()))
        assertFalse(Crypto.isParseableHeader(
            """{"salt":"AA=="}""".toByteArray()))
    }

    @Test fun totpParamsStrict() {
        // 解析/生成严格报错，不静默生成错误码
        assertTrue(Totp.remainingSeconds(0) in 1..5)
        assertThrows(IllegalArgumentException::class.java) {
            Totp.parseOtpauth(
                "otpauth://totp/X:a?secret=JBSWY3DPEHPK3PXP&digits=99")
        }
        assertThrows(IllegalArgumentException::class.java) {
            Totp.parseOtpauth(
                "otpauth://totp/X:a?secret=JBSWY3DPEHPK3PXP&period=0")
        }
        assertThrows(IllegalArgumentException::class.java) {
            Totp.parseOtpauth(
                "otpauth://totp/X:a?secret=JBSWY3DPEHPK3PXP&algorithm=MD5")
        }
        assertThrows(IllegalArgumentException::class.java) {
            Totp.code("JBSWY3DPEHPK3PXP", digits = 7)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Totp.code("", digits = 6)
        }
    }

    @Test fun csvPasswordSpacesAndBom() {
        val data = VaultData()
        val rec = VaultRecord(title = "测试", fields = mutableListOf(
            FieldItem.of(FieldTypes.USERNAME, "账号", "user"),
            FieldItem.of(FieldTypes.PASSWORD, "密码", " pass word ")))
        data.records.add(rec)
        val csv = Csv.export(data.records, data.categories)
        assertTrue(csv.startsWith("\uFEFF"))
        val imported = Csv.importInto(VaultData(), csv.toByteArray(Charsets.UTF_8)).records
        assertEquals(1, imported.size)
        assertEquals(" pass word ",
            imported[0].firstField(FieldTypes.PASSWORD)?.value)
    }

    @Test fun applyEditNoChangeKeepsUpdatedAt() {
        val data = VaultData()
        val rec = recordWithPassword("v1").apply { updatedAt = 1000 }
        data.records.add(rec)
        data.applyEdit(rec.deepCopy(), historyEnabled = true, now = 5000)
        assertEquals(1000L, data.records[0].updatedAt)
        assertTrue(data.records[0].history.isEmpty())
    }

    @Test fun deleteCategoryCleansTrashAndHistory() {
        val data = VaultData()
        val cat = data.categories[0]
        val rec = recordWithPassword("v1").apply { categoryId = cat.id }
        data.records.add(rec)
        val edited = rec.deepCopy().apply {
            fields[1] = fields[1].copy(value = "v2")
        }
        data.applyEdit(edited, historyEnabled = true, now = 2000)
        data.moveToTrash(rec.id, now = 3000)
        data.deleteCategory(cat.id)
        assertEquals("", data.trash[0].categoryId)
        assertEquals("", data.trash[0].history[0].categoryId)
    }

    @Test fun fromJsonTolerantAndDedupesIds() {
        val json = """{"version":2,"records":[
            {"id":"dup","title":"一","fields":[]},
            {"id":"dup","title":"二","fields":[]},
            {"id":"","title":"三","fields":[]},
            "坏记录",
            {"id":"ok","title":"四","fields":[
                {"id":"f","type":"totp","label":"二次验证","value":"JBSWY3DPEHPK3PXP",
                 "secret":true,"totpDigits":99,"totpPeriod":0,"totpAlgorithm":"MD5"}]}
        ]}"""
        val data = VaultData.fromJsonString(json)
        assertEquals(4, data.records.size)
        assertEquals(4, data.records.map { it.id }.distinct().size)
        val f = data.records.last().fields[0]
        // 非法参数保留原样并在加载报告中明示，生成时明确报错
        assertEquals(99, f.totpDigits); assertEquals(0, f.totpPeriod)
        assertEquals("MD5", f.totpAlgorithm)
        assertTrue(data.loadWarnings.isNotEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            Totp.code(f.value, f.totpDigits, f.totpPeriod, f.totpAlgorithm)
        }
    }

    // ---------- 第一批数据风险修复 ----------

    @Test fun unsupportedFormatRejectedAndNewWritesAreV2() {
        val plain = """{"version":2,"records":[]}"""
        // 未知格式明确报不支持而非密码错误
        val v1 = """{"magic":"MIXIA1","iterations":100000,""" +
            """"salt":"AAECAwQFBgcICQoLDA0ODw==","iv":"AQIDBAUGBwgJCgsM",""" +
            """"data":"AAAAAAAAAAAAAAAAAAAAAA=="}"""
        assertThrows(Crypto.UnsupportedVersion::class.java) {
            Crypto.decryptVault(v1.toByteArray(), "old-password-1".toCharArray())
        }
        // 当前格式 MIXIA2 写入/读取完整可用并带版本号
        val (v2, _) = Crypto.encryptVault(plain, "new-password-1".toCharArray(),
            rev = 7, revAt = 12345)
        val header = Crypto.headerInfo(v2)
        assertEquals(7L, header.rev)
        assertEquals(12345L, header.revAt)
        assertEquals(plain, Crypto.decryptVault(v2, "new-password-1".toCharArray()).first)
    }

    @Test fun aadBindsHeaderTamperingFails() {
        val plain = "secret-data"
        val (bytes, key) = Crypto.encryptVault(plain, "password-123".toCharArray(),
            rev = 3, revAt = 999)
        fun tamper(mutate: (org.json.JSONObject) -> Unit): ByteArray {
            val o = org.json.JSONObject(String(bytes, Charsets.UTF_8))
            mutate(o)
            return o.toString().toByteArray(Charsets.UTF_8)
        }
        // 盐被换：密码派生与 AAD 双重失败
        val saltTampered = tamper {
            it.put("salt", java.util.Base64.getEncoder()
                .encodeToString(ByteArray(16) { 9 }))
        }
        assertThrows(Crypto.WrongPassword::class.java) {
            Crypto.decryptVault(saltTampered, "password-123".toCharArray())
        }
        // 迭代次数被改（仍在合法范围）：AAD 不匹配
        val iterTampered = tamper { it.put("iterations", 600_001) }
        assertThrows(Crypto.WrongPassword::class.java) {
            Crypto.decryptVault(iterTampered, "password-123".toCharArray())
        }
        // 版本号被改小（伪造旧版本）：AAD 不匹配，用密钥也解不开
        val revTampered = tamper { it.put("rev", 1) }
        assertThrows(Crypto.DecryptFailed::class.java) {
            Crypto.decryptWithKey(revTampered, key)
        }
        // IV 被换
        val ivTampered = tamper {
            it.put("iv", java.util.Base64.getEncoder()
                .encodeToString(ByteArray(12) { 7 }))
        }
        assertThrows(Crypto.DecryptFailed::class.java) {
            Crypto.decryptWithKey(ivTampered, key)
        }
        // 头损坏与密码错误分型
        assertThrows(Crypto.CorruptFile::class.java) {
            Crypto.decryptVault("not json".toByteArray(), "x".toCharArray())
        }
        assertThrows(Crypto.CorruptFile::class.java) {
            Crypto.validateHeader("""{"magic":"OTHER"}""".toByteArray())
        }
    }

    @Test fun kdfUpgradeDetection() {
        assertTrue(Crypto.needsKdfUpgrade(100_000, 16))
        assertTrue(Crypto.needsKdfUpgrade(600_000, 8))
        assertFalse(Crypto.needsKdfUpgrade(600_000, 16))
        assertFalse(Crypto.needsKdfUpgrade(700_000, 32))
        // 盐指纹稳定且随盐/迭代变化
        val salt = ByteArray(16) { 1 }
        assertEquals(Crypto.saltFingerprint(salt, 600_000),
            Crypto.saltFingerprint(salt.copyOf(), 600_000))
        assertFalse(Crypto.saltFingerprint(salt, 600_000) ==
            Crypto.saltFingerprint(ByteArray(16) { 2 }, 600_000))
        assertFalse(Crypto.saltFingerprint(salt, 600_000) ==
            Crypto.saltFingerprint(salt, 100_000))
    }

    @Test fun vaultRevRoundTripAndDefault() {
        val data = VaultData()
        data.bumpRev(1000)
        data.bumpRev(2000)
        assertEquals(2L, data.rev)
        assertEquals(2000L, data.revAt)
        val restored = VaultData.fromJsonString(data.toJsonString())
        assertEquals(2L, restored.rev)
        assertEquals(2000L, restored.revAt)
        val noHistory = VaultData.fromJsonString("""{"version":2,"records":[]}""")
        assertEquals(0L, noHistory.rev)
    }

    @Test fun csvFormulaInjectionEscaped() {
        val rec = VaultRecord(
            title = "=2+5+cmd|' /C calc'!A0",
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "@evil"),
                FieldItem.of(FieldTypes.PASSWORD, "密码", "+SUM(A1:A9)"),
                FieldItem.of(FieldTypes.URL, "链接", "https://example.com"),
                FieldItem.of(FieldTypes.NOTE, "备注", "-2+3"),
                FieldItem.of(FieldTypes.TEXT, "普通", "hello")
            )
        )
        val csv = Csv.export(listOf(rec))
        // 传统列公式单元格被单引号前缀中和
        assertTrue(csv, csv.contains("'=2+5"))
        assertTrue(csv, csv.contains("'@evil"))
        assertTrue(csv, csv.contains("'+SUM"))
        assertTrue(csv, csv.contains("'-2+3"))
        assertTrue(csv, csv.contains("hello"))
        // fields JSON 列往返仍精确还原原始密码
        val imported = Csv.importInto(VaultData(), csv.toByteArray(Charsets.UTF_8)).records
        assertEquals("+SUM(A1:A9)",
            imported[0].firstField(FieldTypes.PASSWORD)?.value)
    }

    @Test fun searchExcludesSecretValuesByDefault() {
        val rec = VaultRecord(
            title = "银行", categoryId = "cat_finance",
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "du_user"),
                FieldItem.of(FieldTypes.PASSWORD, "密码", "hunter2secret"),
                FieldItem(type = FieldTypes.TOTP, label = "二次验证",
                    value = "JBSWY3DPEHPK3PXP", secret = false),
                FieldItem.of(FieldTypes.TEXT, "恢复码", "ABCD-9999").copy(secret = true),
                FieldItem.of(FieldTypes.TEXT, "会员号", "VIP12345")
            )
        )
        // 标题/账号/字段名/非保密值可搜
        assertTrue(rec.matchesQuery("银行"))
        assertTrue(rec.matchesQuery("du_user"))
        assertTrue(rec.matchesQuery("恢复码"))
        assertTrue(rec.matchesQuery("VIP123"))
        // 保密值默认不可搜（secret=false 的 TOTP 也算保密）
        assertFalse(rec.matchesQuery("hunter2"))
        assertFalse(rec.matchesQuery("JBSWY3"))
        assertFalse(rec.matchesQuery("ABCD-9999"))
        // 手动打开开关后可搜
        assertTrue(rec.matchesQuery("hunter2", includeSecretValues = true))
        // 副标题不露密码
        assertEquals("du_user", rec.subtitle())
        val onlyPw = VaultRecord(title = "x", fields = mutableListOf(
            FieldItem(type = FieldTypes.PASSWORD, label = "密码",
                value = "onlysecret", secret = false)))
        assertEquals("", onlyPw.subtitle())
    }

    @Test fun masterPasswordPolicy() {
        // 太短/常见/顺序/单类字符太短 一律拦截
        assertTrue(MasterPasswordPolicy.validate("123456") != null)
        assertTrue(MasterPasswordPolicy.validate("password123") != null)
        assertTrue(MasterPasswordPolicy.validate("0123456789") != null)
        assertTrue(MasterPasswordPolicy.validate("abcdefghij") != null)
        assertTrue(MasterPasswordPolicy.validate("aaaaaaaaaaaa") != null)
        assertTrue(MasterPasswordPolicy.validate("onlylowercase") != null)
        assertTrue(MasterPasswordPolicy.validate("123456789012") != null)
        // 长口令与混合密码通过
        assertEquals(null, MasterPasswordPolicy.validate("correct horse battery"))
        assertEquals(null, MasterPasswordPolicy.validate("Mixia-2026-December!"))
        assertEquals(null, MasterPasswordPolicy.validate("aB3xY9kLmN"))
        assertEquals(null, MasterPasswordPolicy.validate("我家楼下有家面馆特别好吃"))
    }

    @Test fun limitedIoStopsAtLimit() {
        val data = ByteArray(1000) { 1 }
        assertEquals(1000, LimitedIO.readLimited(
            java.io.ByteArrayInputStream(data), 1000).size)
        assertThrows(LimitedIO.TooLarge::class.java) {
            LimitedIO.readLimited(java.io.ByteArrayInputStream(data), 999)
        }
        // 无限流也不能把内存吃光：超限即停
        val infinite = object : java.io.InputStream() {
            override fun read() = 1
            override fun read(b: ByteArray, off: Int, len: Int) = len
        }
        assertThrows(LimitedIO.TooLarge::class.java) {
            LimitedIO.readLimited(infinite, 1024 * 1024)
        }
    }

    @Test fun crashSanitizerRedacts() {
        val e = IllegalStateException(
            "failed /data/user/0/com.mixia.app/files/vault.mbx " +
                "https://dav.example.com/dav/mixia-backup.mbx " +
                "otpauth://totp/GitHub:du?secret=JBSWY3DPEHPK3PXPJBSWY3DP " +
                "user@example.com token=ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789")
        val out = CrashSanitizer.format("header", e)
        assertFalse(out, out.contains("/data/user"))
        assertFalse(out, out.contains("dav.example.com"))
        assertFalse(out, out.contains("JBSWY3DPEHPK3PXP"))
        assertFalse(out, out.contains("user@example.com"))
        assertFalse(out, out.contains("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"))
        assertTrue(out.contains("IllegalStateException"))
    }

    @Test fun webDavUrlRequiresHttps() {
        assertEquals("https://dav.example.com/dav/mixia-backup.mbx",
            WebDavUrl.target("https://dav.example.com/dav/"))
        assertEquals("https://dav.example.com/x/custom.mbx",
            WebDavUrl.target("https://dav.example.com/x/custom.mbx"))
        assertThrows(IllegalArgumentException::class.java) {
            WebDavUrl.target("http://dav.example.com/dav/")
        }
        assertThrows(IllegalArgumentException::class.java) {
            WebDavUrl.target("dav.example.com/dav/")
        }
        assertThrows(IllegalArgumentException::class.java) {
            WebDavUrl.target("https://user:pass@dav.example.com/dav/")
        }
        assertThrows(IllegalArgumentException::class.java) {
            WebDavUrl.target("https://dav.example.com/dav#x")
        }
        // 文件型地址临时名与正式文件不同且唯一
        val tmp1 = WebDavUrl.tmpTarget("https://dav.example.com/x/custom.mbx")
        val tmp2 = WebDavUrl.tmpTarget("https://dav.example.com/x/custom.mbx")
        assertTrue(tmp1.startsWith("https://dav.example.com/x/custom.mbx.tmp-"))
        assertTrue(tmp1 != tmp2)
    }

    @Test fun backupVersionDecisions() {
        assertEquals(BackupVersionDecision.OK,
            BackupVersion.decide(remoteRev = 3, localRev = 5, force = false))
        assertEquals(BackupVersionDecision.OK,
            BackupVersion.decide(remoteRev = 5, localRev = 5, force = false))
        assertEquals(BackupVersionDecision.REMOTE_NEWER,
            BackupVersion.decide(remoteRev = 6, localRev = 5, force = false))
        assertEquals(BackupVersionDecision.REMOTE_UNKNOWN,
            BackupVersion.decide(remoteRev = -1, localRev = 5, force = false))
        assertEquals(BackupVersionDecision.REMOTE_UNKNOWN,
            BackupVersion.decide(remoteRev = 3, localRev = 0, force = false))
        assertEquals(BackupVersionDecision.OK,
            BackupVersion.decide(remoteRev = 6, localRev = 5, force = true))
        assertTrue(BackupVersion.isRemoteOlder(3, 5))
        assertFalse(BackupVersion.isRemoteOlder(5, 5))
        assertFalse(BackupVersion.isRemoteOlder(-1, 5))
    }

    @Test fun backupFallbackMatrix() {
        val saltA = ByteArray(16) { 1 }
        val saltB = ByteArray(16) { 2 }
        // 主头完好 + .bak 同盐同迭代：可回退（密文损坏场景）
        assertFalse(BackupFallback.shouldTryBackup(
            mainHeaderParseable = true, mainSalt = saltA, mainIterations = 600_000,
            bakSalt = saltA, bakIterations = 600_000,
            bakMatchesFingerprint = false, hasFingerprint = true))
        // 主头完好 + .bak 异盐且指纹不符：旧密码回滚，拒绝
        assertFalse(BackupFallback.shouldTryBackup(
            mainHeaderParseable = true, mainSalt = saltA, mainIterations = 600_000,
            bakSalt = saltB, bakIterations = 600_000,
            bakMatchesFingerprint = false, hasFingerprint = true))
        // 主盐损坏 + .bak 指纹相符：可回退
        assertTrue(BackupFallback.shouldTryBackup(
            mainHeaderParseable = true, mainSalt = saltB, mainIterations = 600_000,
            bakSalt = saltA, bakIterations = 600_000,
            bakMatchesFingerprint = true, hasFingerprint = true))
        // 主头损坏 + 无指纹：.bak 可恢复；有指纹且不符：拒绝
        assertTrue(BackupFallback.shouldTryBackup(
            mainHeaderParseable = false, mainSalt = null, mainIterations = -1,
            bakSalt = saltA, bakIterations = 600_000,
            bakMatchesFingerprint = false, hasFingerprint = false))
        assertFalse(BackupFallback.shouldTryBackup(
            mainHeaderParseable = false, mainSalt = null, mainIterations = -1,
            bakSalt = saltB, bakIterations = 600_000,
            bakMatchesFingerprint = false, hasFingerprint = true))
    }

    @Test fun snapshotReencryptKeepsDecryptableDeletesOthers() {
        val dir = java.nio.file.Files.createTempDirectory("mixia-reenc").toFile()
        try {
            val oldSalt = Crypto.randomBytes(16)
            val oldKey = Crypto.deriveKey("old-pass-123".toCharArray(), oldSalt)
            val newSalt = Crypto.randomBytes(16)
            val newKey = Crypto.deriveKey("new-pass-456".toCharArray(), newSalt)
            val snap1 = java.io.File(dir, "snap-1-a.mbx").apply {
                writeBytes(Crypto.encryptWithKey("plain-one", oldKey, oldSalt,
                    Crypto.ITERATIONS, rev = 1))
            }
            val snap2 = java.io.File(dir, "snap-2-b.mbx").apply {
                writeBytes(Crypto.encryptVault("plain-two",
                    "other-pass-789".toCharArray()).first)
            }
            val (kept, removed) = SnapshotCrypto.reencryptAll(
                listOf(snap1, snap2),
                decrypt = { bytes ->
                    runCatching { Crypto.decryptWithKey(bytes, oldKey) }.getOrNull()
                },
                encrypt = { plain ->
                    Crypto.encryptWithKey(plain, newKey, newSalt, Crypto.ITERATIONS)
                })
            assertEquals(1, kept)
            assertEquals(1, removed)
            assertTrue(snap1.exists())
            assertFalse(snap2.exists())
            // 重加密后新密钥可解、旧密钥解不开
            assertEquals("plain-one",
                Crypto.decryptWithKey(snap1.readBytes(), newKey))
            assertThrows(Crypto.DecryptFailed::class.java) {
                Crypto.decryptWithKey(snap1.readBytes(), oldKey)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun atomicClearSnapshotsAndDeleteBackup() {
        val dir = java.nio.file.Files.createTempDirectory("mixia-clear").toFile()
        try {
            val file = java.io.File(dir, "vault.mbx")
            AtomicFiles.writeAtomic(file, "v1".toByteArray())
            AtomicFiles.writeAtomic(file, "v2".toByteArray())
            assertTrue(AtomicFiles.backupOf(file).exists())
            assertTrue(AtomicFiles.deleteBackup(file))
            assertFalse(AtomicFiles.backupOf(file).exists())
            // keepBackup=false 写入清掉 .bak
            AtomicFiles.writeAtomic(file, "v3".toByteArray())
            assertTrue(AtomicFiles.backupOf(file).exists())
            AtomicFiles.writeAtomic(file, "v4".toByteArray(), keepBackup = false)
            assertFalse(AtomicFiles.backupOf(file).exists())
            val snapDir = java.io.File(dir, "snapshots").apply { mkdirs() }
            AtomicFiles.saveSnapshot(snapDir, "s1".toByteArray(), "hash0001", now = 1)
            AtomicFiles.saveSnapshot(snapDir, "s2".toByteArray(), "hash0002", now = 2)
            assertEquals(2, AtomicFiles.listSnapshots(snapDir).size)
            AtomicFiles.clearSnapshots(snapDir)
            assertEquals(0, AtomicFiles.listSnapshots(snapDir).size)
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---------- 第二批功能缺陷修复 ----------

    @Test fun foregroundIdleLock() {
        assertTrue(AutoLockPolicy.shouldLockAfterForegroundIdle(-1, 61_000))
        assertFalse(AutoLockPolicy.shouldLockAfterForegroundIdle(-1, 59_000))
        assertTrue(AutoLockPolicy.shouldLockAfterForegroundIdle(5, 5 * 60_000L + 1))
        assertFalse(AutoLockPolicy.shouldLockAfterForegroundIdle(0, Long.MAX_VALUE / 2))
    }

    @Test fun backoffMonotonicAndBoot() {
        // 同一开机周期改墙钟绕不过
        assertEquals(30L, UnlockBackoff.remainingSeconds(
            nowWallMs = 999_999_999, nowElapsedMs = 1000,
            untilWallMs = 0, untilElapsedMs = 31_000, sameBoot = true))
        // 重启后用墙钟兜底
        assertEquals(20L, UnlockBackoff.remainingSeconds(
            nowWallMs = 10_000, nowElapsedMs = 500,
            untilWallMs = 30_000, untilElapsedMs = 999_999, sameBoot = false))
        assertEquals(0L, UnlockBackoff.remainingSeconds(50_000, 50_000, 30_000, 30_000, true))
        assertTrue(BiometricErrors.message(7).contains("锁定"))
        assertTrue(BiometricErrors.isCancel(10))
    }

    @Test fun jsonVersionAndCategoryRefs() {
        assertThrows(IllegalArgumentException::class.java) {
            VaultData.fromJsonString("""{"version":99,"records":[]}""")
        }
        // 分类 id 与记录 id 撞名不互相挤掉；失效引用修正并报告
        val json = """{"version":2,
            "categories":[{"id":"same","name":"社交"}],
            "records":[{"id":"same","title":"一","categoryId":"same","fields":[]},
                       {"id":"r2","title":"二","categoryId":"missing","fields":[]}],
            "trash":[{"id":"r3","title":"三","deletedAt":0,"fields":[]}]}"""
        val data = VaultData.fromJsonString(json)
        assertEquals("same", data.categories[0].id)
        assertEquals("same", data.records[0].categoryId)
        assertEquals("", data.records[1].categoryId)
        assertTrue(data.trash[0].deletedAt > 0)
        assertTrue(data.loadWarnings.isNotEmpty())
    }

    @Test fun trashRestoreDuplicateIdAndPurgeAnomaly() {
        val data = VaultData()
        val a = VaultRecord(title = "A")
        data.records.add(a)
        val b = a.deepCopy().apply { deletedAt = 0 }
        data.trash.add(b)
        assertTrue(data.restoreFromTrash(b.id))
        assertEquals(2, data.records.size)
        assertEquals(2, data.records.map { it.id }.distinct().size)
        val c = VaultRecord(title = "C", deletedAt = Long.MAX_VALUE)
        data.trash.add(c)
        val now = System.currentTimeMillis()
        assertEquals(0, data.purgeExpiredTrash(now))
        assertEquals(now, data.trash[0].deletedAt)
    }

    @Test fun csvEncodingDelimiterAndReport() {
        val csv = "title;username;password;url\n微信;du;pw123456;https://a.com\n" +
            "微信;du;pw123456;https://b.com\n"
        val data = VaultData()
        val report = Csv.importInto(data, csv.toByteArray(Charsets.UTF_8))
        // 同标题账号密码但网址不同不误杀
        assertEquals(2, report.records.size)
        // 再次导入完全重复跳过，不建幽灵分类
        val catsBefore = data.categories.size
        val report2 = Csv.importInto(data, csv.toByteArray(Charsets.UTF_8))
        assertEquals(0, report2.records.size)
        assertEquals(2, report2.duplicateRows)
        assertEquals(catsBefore, data.categories.size)
        // UTF-16LE BOM
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "title,username,password\n银行,du,pw\n".toByteArray(Charsets.UTF_16LE)
        val data2 = VaultData()
        val r3 = Csv.importInto(data2, utf16)
        assertEquals("UTF-16LE", r3.encoding)
        assertEquals("银行", r3.records[0].title)
        // GBK
        val gbk = "title,username,password\n支付宝,du,pw\n"
            .toByteArray(java.nio.charset.Charset.forName("GBK"))
        val r4 = Csv.importInto(VaultData(), gbk)
        assertEquals("GBK", r4.encoding)
        assertEquals("支付宝", r4.records[0].title)
    }

    @Test fun csvExpiryStrictAndSeconds() {
        assertEquals(1_700_000_000_000L, Csv.parseExpiryStrict("1700000000"))
        assertEquals(null, Csv.parseExpiryStrict("2026-13-45"))
        assertEquals(null, Csv.parseExpiryStrict("不是日期"))
        assertTrue((Csv.parseExpiryStrict("2026-12-31") ?: 0) > 0)
        val data = VaultData()
        val report = Csv.importInto(data,
            "title,username,password,expires_at,remind_days\nX,u,p,bad,9999\n"
                .toByteArray())
        assertEquals(0L, report.records[0].expiresAt)
        assertEquals(365, report.records[0].remindDaysBefore)
        assertTrue(report.warnings.isNotEmpty())
    }

    @Test fun csvTotpRowsAndHandEditMerge() {
        val data = VaultData()
        data.totps.add(TotpEntry(issuer = "GitHub", account = "du",
            secret = "JBSWY3DPEHPK3PXP"))
        data.records.add(VaultRecord(title = "微信", fields = mutableListOf(
            FieldItem.of(FieldTypes.USERNAME, "账号", "du"),
            FieldItem.of(FieldTypes.PASSWORD, "密码", "old-pw"))))
        val csv = Csv.export(data.records, data.categories, data.totps)
        val data2 = VaultData()
        val report = Csv.importInto(data2, csv.toByteArray(Charsets.UTF_8))
        assertEquals(1, report.records.size)
        assertEquals(1, report.totps.size)
        assertEquals("GitHub", data2.totps[0].issuer)
        // 手改传统密码列优先于 fields JSON
        val edited = csv.replace("old-pw", "new-pw")
        val data3 = VaultData()
        Csv.importInto(data3, edited.toByteArray(Charsets.UTF_8))
        // fields JSON 里仍有 old-pw 一处、传统列 new-pw：合并后取手改列
        assertEquals("new-pw",
            data3.records[0].firstField(FieldTypes.PASSWORD)?.value)
    }

    @Test fun cryptoBomNewlineAndFutureVersion() {
        val (bytes, _) = Crypto.encryptVault("hello-vault",
            "password-123".toCharArray())
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            bytes
        assertEquals("hello-vault",
            Crypto.decryptVault(bom, "password-123".toCharArray()).first)
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            String(bytes, Charsets.UTF_8).toByteArray(Charsets.UTF_16LE)
        assertEquals("hello-vault",
            Crypto.decryptVault(utf16, "password-123".toCharArray()).first)
        val future = String(bytes, Charsets.UTF_8)
            .replace("MIXIA2", "MIXIA9").toByteArray()
        assertThrows(Crypto.UnsupportedVersion::class.java) {
            Crypto.validateHeader(future)
        }
    }

    @Test fun totpStrictParsing() {
        assertThrows(IllegalArgumentException::class.java) {
            Totp.parseOtpauth(
                "otpauth://hotp/X:a?secret=JBSWY3DPEHPK3PXP&counter=1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            Totp.parseOtpauth("otpauth://totp/X:a?secret=")
        }
        val e = Totp.parseOtpauth(
            "otpauth://totp/Issuer:a+b?secret=JBSWY3DPEHPK3PXP&issuer=Issuer")
        assertEquals("a+b", e.account)
        assertFalse(OtpauthPaste.shouldParse("otpauth://totp/X?secret=",
            "otpauth://totp/X?secret=J"))
        assertTrue(OtpauthPaste.shouldParse("",
            "otpauth://totp/X:a?secret=JBSWY3DPEHPK3PXP"))
    }

    @Test fun reminderMissedCatchUp() {
        val day = 24L * 3600 * 1000
        val now = 100 * day
        // 明天过期、提前 7 天提醒已错过：补发
        val t = ReminderLogic.nextTrigger(now + day, 7, now, 0) { it }
        assertEquals(now + 10_000, t)
        // 已通知过同一轮不重复
        assertEquals(null, ReminderLogic.nextTrigger(
            now + day, 7, now, now + day) { it })
        // 未来提醒正常排
        assertEquals(now + 3 * day, ReminderLogic.nextTrigger(
            now + 10 * day, 7, now, 0) { it })
        // 过期太久不补
        assertEquals(null, ReminderLogic.nextTrigger(
            now - 30 * day, 3, now, 0) { it })
    }

    @Test fun securityAuditConsistentAndEmpty() {
        val empty = SecurityAudit.analyze(VaultData())
        assertEquals(null, empty.score)
        assertEquals(0, empty.totalIssues)
        val data = VaultData()
        val now = System.currentTimeMillis()
        data.records.add(VaultRecord(title = "弱", updatedAt = now,
            expiresAt = now - 1000, fields = mutableListOf(
                FieldItem.of(FieldTypes.PASSWORD, "密码", "123456"),
                FieldItem(type = FieldTypes.TOTP, label = "二次验证",
                    value = "!!bad!!", secret = true))))
        data.totps.add(TotpEntry(issuer = "X", secret = "!!bad!!"))
        val audit = SecurityAudit.analyze(data, now)
        assertTrue(audit.weak.isNotEmpty())
        assertTrue(audit.expired.isNotEmpty())
        assertTrue(audit.invalidTotpRecords.isNotEmpty())
        assertTrue(audit.invalidTotpEntries.isNotEmpty())
        assertTrue(audit.totalIssues >= 4)
        assertTrue((audit.score ?: 100) < 100)
    }

    @Test fun snapshotPruneByTimestampAndOrphans() {
        val names = listOf("snap-9-a.mbx", "snap-100-b.mbx", "snap-20-c.mbx",
            "snap-3-d.mbx", "snap-50-e.mbx", "snap-7-f.mbx")
        assertEquals(listOf("snap-3-d.mbx"),
            AtomicFiles.snapshotsToPrune(names, keep = 5))
        val dir = java.nio.file.Files.createTempDirectory("mixia-orphan").toFile()
        try {
            java.io.File(dir, "snap-1-a.mbx.bak").writeText("orphan")
            java.io.File(dir, "vault.mbx.123.tmp").writeText("tmp")
            java.io.File(dir, "vault.mbx.bak").writeText("keep")
            AtomicFiles.cleanupTempFiles(dir)
            assertFalse(java.io.File(dir, "snap-1-a.mbx.bak").exists())
            assertFalse(java.io.File(dir, "vault.mbx.123.tmp").exists())
            assertTrue(java.io.File(dir, "vault.mbx.bak").exists())
        } finally {
            dir.deleteRecursively()
        }
    }


    // ---------- 第三批（56-99）新增 ----------
    @Test fun generatorGuaranteesEachClass() {
        repeat(200) {
            val pw = PasswordGen.generate(12, true, true, true, true, false)
            assertEquals(12, pw.length)
            assertTrue(pw.any { it.isLowerCase() })
            assertTrue(pw.any { it.isUpperCase() })
            assertTrue(pw.any { it.isDigit() })
            assertTrue(pw.any { !it.isLetterOrDigit() })
        }
        repeat(100) {
            val pw = PasswordGen.generate(8, false, false, true, false, true)
            assertTrue(pw.all { it.isDigit() && it != '0' && it != '1' })
        }
        // 长度小于类别数不崩
        assertEquals(2, PasswordGen.generate(2, true, true, true, true, false).length)
    }

    @Test fun strengthLongPassphraseAndCommonPattern() {
        // 长口令不低估
        assertTrue(PasswordGen.strength("correct horse battery staple") >= 3)
        assertTrue(PasswordGen.strength("wo-de-mi-ma-hen-chang-2026") >= 3)
        // 套路密码不高估
        assertTrue(PasswordGen.strength("Password123!") <= 1)
        assertTrue(PasswordGen.strength("Qwerty123!") <= 2)
        assertEquals(0, PasswordGen.strength("aaaaaaaaaaaa"))
        assertTrue(PasswordGen.strength("Xk9#mQ2\$vL8pR4nW") >= 3)
    }

    @Test fun masterPasswordNfcCompatibility() {
        // e + 组合重音（NFD）与 é（NFC）互通：设密/解锁一律 NFC 规范化
        val nfd = "cafe\u0301-mima-2026".toCharArray()
        val nfc = "caf\u00e9-mima-2026".toCharArray()
        val (bytes, key) = Crypto.encryptVault("hello", nfd.copyOf())
        key.fill(0)
        val (plain, key2) = Crypto.decryptVault(bytes, nfc.copyOf())
        assertEquals("hello", plain); key2.fill(0)
        val (plain2, key3) = Crypto.decryptVault(bytes, nfd.copyOf())
        assertEquals("hello", plain2); key3.fill(0)
        assertThrows(Crypto.WrongPassword::class.java) {
            Crypto.decryptVault(bytes, "wrong-password".toCharArray())
        }
    }

    @Test fun secretFlagImportBypassBlocked() {
        val json = """{"version":2,"records":[{"id":"r1","title":"x","fields":[
            {"id":"f1","type":"password","label":"密码","value":"s3cret","secret":false},
            {"id":"f2","type":"username","label":"账号","value":"user1","secret":false}
        ]}],"categories":[]}"""
        val data = VaultData.fromJsonString(json)
        val rec = data.records.single()
        assertTrue(rec.fields[0].secret)
        assertEquals("user1", rec.subtitle())
        assertFalse(rec.matchesQuery("s3cret"))
        assertTrue(rec.matchesQuery("s3cret", includeSecretValues = true))
    }

    @Test fun categoryIconAndNameCaps() {
        assertEquals(null, CategoryIcons.validateTextIcon("🦊"))
        assertEquals(null, CategoryIcons.validateTextIcon("银"))
        assertTrue(CategoryIcons.validateTextIcon("银银行") != null)
        assertTrue(CategoryIcons.validateTextIcon("") != null)
        assertEquals(null, CategoryIcons.validateName("金融"))
        assertTrue(CategoryIcons.validateName("x".repeat(31)) != null)
        // 导入超限图标降级、超长名截断
        val bigIcon = "img:" + "a".repeat(CategoryIcons.MAX_CUSTOM_ICON_LENGTH + 1)
        val json = org.json.JSONObject().apply {
            put("version", 2)
            put("categories", org.json.JSONArray().put(
                org.json.JSONObject().apply {
                    put("id", "c1"); put("name", "x".repeat(50))
                    put("icon", bigIcon)
                }))
            put("records", org.json.JSONArray())
        }.toString()
        val data = VaultData.fromJsonString(json)
        assertEquals(CategoryIcons.MAX_NAME_LENGTH, data.categories[0].name.length)
        assertEquals("🏷️", data.categories[0].icon)
    }

    @Test fun categoryDeleteMergeUndo() {
        val data = VaultData()
        val a = Category("ca", "甲"); val b = Category("cb", "乙")
        data.categories.clear(); data.categories.addAll(listOf(a, b))
        val rec = VaultRecord(title = "r", categoryId = "ca")
        rec.history.add(rec.snapshot().apply { categoryId = "ca" })
        data.records.add(rec)
        data.trash.add(VaultRecord(title = "t", categoryId = "ca",
            deletedAt = System.currentTimeMillis()))
        assertEquals(1 to 1, data.categoryImpact("ca"))
        val removal = data.deleteCategoryWithUndo("ca")!!
        assertEquals(2, removal.affectedCount)
        assertEquals("", rec.categoryId)
        assertEquals("", rec.history[0].categoryId)
        data.undoCategoryRemoval(removal)
        assertEquals("ca", rec.categoryId)
        assertEquals("ca", rec.history[0].categoryId)
        assertEquals(listOf("ca", "cb"), data.categories.map { it.id })
        val merged = data.mergeCategory("ca", "cb")!!
        assertEquals("cb", rec.categoryId)
        assertEquals(listOf("cb"), data.categories.map { it.id })
        data.undoCategoryRemoval(merged)
        assertEquals("ca", rec.categoryId)
        assertEquals(listOf("ca", "cb"), data.categories.map { it.id })
        assertEquals(null, data.mergeCategory("ca", "ca"))
        assertEquals(null, data.deleteCategoryWithUndo("不存在"))
    }

    @Test fun cloneNamingNoStacking() {
        assertEquals("微信 副本", CloneNaming.cloneTitle("微信", listOf("微信")))
        assertEquals("微信 副本 2",
            CloneNaming.cloneTitle("微信 副本", listOf("微信", "微信 副本")))
        assertEquals("微信 副本 3", CloneNaming.cloneTitle("微信 副本 2",
            listOf("微信", "微信 副本", "微信 副本 2")))
    }

    @Test fun exportNamingDated() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, 11, 13, 14, 48, 0)
        }
        assertEquals("mixia-backup-20261213-1448.mbx",
            ExportNaming.fileName("mbx", cal.timeInMillis))
        assertEquals("mixia-export-20261213-1448.csv",
            ExportNaming.fileName("csv", cal.timeInMillis))
    }

    @Test fun friendlyErrorSanitizes() {
        assertEquals("无法连接服务器，请检查网络和服务器地址",
            FriendlyError.message(java.net.UnknownHostException("dav.example.com")))
        val msg = FriendlyError.message(
            IllegalStateException("连接 https://dav.example.com/dav/ 失败"))
        assertFalse(msg.contains("https://"))
        assertEquals("操作失败，请重试",
            FriendlyError.message(RuntimeException("boom english")))
        assertEquals("主密码不正确",
            FriendlyError.message(Crypto.WrongPassword()))
    }

    @Test fun fieldLabelsDisambiguated() {
        val fields = listOf(
            FieldItem.of(FieldTypes.PASSWORD),
            FieldItem.of(FieldTypes.USERNAME),
            FieldItem.of(FieldTypes.PASSWORD),
            FieldItem.of(FieldTypes.PASSWORD, "银行卡密码"))
        val labels = FieldLabels.disambiguated(fields)
        assertEquals("密码", labels[fields[0].id])
        assertEquals("账号", labels[fields[1].id])
        assertEquals("密码 2", labels[fields[2].id])
        assertEquals("银行卡密码", labels[fields[3].id])
    }

    @Test fun storageFormatHuman() {
        assertEquals("512 B", StorageFormat.human(512))
        assertEquals("2 KB", StorageFormat.human(2048))
        assertEquals("1.5 MB", StorageFormat.human(1572864))
    }

    @Test fun securityAuditCachedByRev() {
        val data = VaultData()
        data.records.add(VaultRecord(title = "a", fields = mutableListOf(
            FieldItem.of(FieldTypes.PASSWORD, "密码", "123456"))))
        val first = SecurityAudit.analyze(data)
        val second = SecurityAudit.analyze(data)
        assertTrue(first === second)
        data.bumpRev()
        val third = SecurityAudit.analyze(data)
        assertTrue(first !== third)
    }

    @Test fun reminderLogicNineAm() {
        fun dayStart9am(ms: Long): Long {
            val cal = java.util.Calendar.getInstance()
            cal.timeInMillis = ms
            cal.set(java.util.Calendar.HOUR_OF_DAY, 9)
            cal.set(java.util.Calendar.MINUTE, 0)
            cal.set(java.util.Calendar.SECOND, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        val cal = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, 10)
            set(java.util.Calendar.HOUR_OF_DAY, 23)
            set(java.util.Calendar.MINUTE, 59)
        }
        val expires = cal.timeInMillis
        val trigger = ReminderLogic.nextTrigger(
            expires, 3, System.currentTimeMillis(), 0, ::dayStart9am)!!
        val tc = java.util.Calendar.getInstance().apply {
            timeInMillis = trigger }
        assertEquals(9, tc.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(dayStart9am(expires - 3L * 24 * 3600 * 1000), trigger)
    }

    @Test fun clipboardClearPolicyBackgroundUnreadableStillClears() {
        // 自己的内容要清；后台路径（闹钟/锁定）读不到也要尝试清，
        // 旧实现卡死在这里导致复制后等一会不清除
        assertTrue(ClipboardClearPolicy.shouldBlindClear(
            ClipboardClearPolicy.ReadState.OURS, verifiedForeground = false))
        assertTrue(ClipboardClearPolicy.shouldBlindClear(
            ClipboardClearPolicy.ReadState.UNREADABLE,
            verifiedForeground = false))
        // 用户后来复制的其他内容绝不能清；空剪贴板无需清
        assertFalse(ClipboardClearPolicy.shouldBlindClear(
            ClipboardClearPolicy.ReadState.OTHER, verifiedForeground = false))
        assertFalse(ClipboardClearPolicy.shouldBlindClear(
            ClipboardClearPolicy.ReadState.EMPTY, verifiedForeground = false))
    }

    @Test fun clipboardForegroundCheckNeverBlindClearsUnreadable() {
        // 回前台 onStart/onResume 时窗口还没拿到焦点，读剪贴板
        // 返回 null（UNREADABLE）：此时盲写会把用户在别的 App
        // 新复制的内容在能读到 OTHER 之前清掉。前台检查只认
        // 读得到的 OURS，读不到保留待补清等焦点到手再查
        assertTrue(ClipboardClearPolicy.shouldBlindClear(
            ClipboardClearPolicy.ReadState.OURS, verifiedForeground = true))
        assertFalse(ClipboardClearPolicy.shouldBlindClear(
            ClipboardClearPolicy.ReadState.UNREADABLE,
            verifiedForeground = true))
        assertFalse(ClipboardClearPolicy.shouldBlindClear(
            ClipboardClearPolicy.ReadState.OTHER, verifiedForeground = true))
        assertFalse(ClipboardClearPolicy.shouldBlindClear(
            ClipboardClearPolicy.ReadState.EMPTY, verifiedForeground = true))
    }

    @Test fun clipboardClearExpiryDefaultThirtySeconds() {
        val copiedAt = 1_000_000L
        assertFalse(ClipboardClearPolicy.isExpired(copiedAt, 30, copiedAt + 29_999))
        assertTrue(ClipboardClearPolicy.isExpired(copiedAt, 30, copiedAt + 30_000))
        assertTrue(ClipboardClearPolicy.isExpired(copiedAt, 15, copiedAt + 60_000))
        // 0 = 不自动清理（锁定仍必清，走另一条路径）；未复制过不触发
        assertFalse(ClipboardClearPolicy.isExpired(copiedAt, 0, copiedAt + 999_999))
        assertFalse(ClipboardClearPolicy.isExpired(0L, 30, copiedAt + 999_999))
    }

    @Test fun clipboardPendingRetainedUntilReadbackVerified() {
        // 写空后读回仍是自己的：写被系统/ROM 静默忽略，必须保留
        // 待补清标记，不能默认写成功删 token（真机：清不掉）
        assertTrue(ClipboardClearPolicy.retainPendingAfterClear(
            writeOk = true,
            readback = ClipboardClearPolicy.ReadState.OURS))
        // 读回读不到：无法验证，同样保留
        assertTrue(ClipboardClearPolicy.retainPendingAfterClear(
            writeOk = true,
            readback = ClipboardClearPolicy.ReadState.UNREADABLE))
        assertTrue(ClipboardClearPolicy.retainPendingAfterClear(
            writeOk = false,
            readback = ClipboardClearPolicy.ReadState.UNREADABLE))
        // 读回已空：验证清掉，解除标记
        assertFalse(ClipboardClearPolicy.retainPendingAfterClear(
            writeOk = true,
            readback = ClipboardClearPolicy.ReadState.EMPTY))
        // 读回是用户新复制的内容：解除标记且绝不能再写
        assertFalse(ClipboardClearPolicy.retainPendingAfterClear(
            writeOk = true,
            readback = ClipboardClearPolicy.ReadState.OTHER))
        // 回前台补清：有待补清标记即使未到时/关闭自动清理也要查；
        // 无标记且未过期不查
        val copiedAt = 1_000_000L
        assertTrue(ClipboardClearPolicy.shouldRecheckOnForeground(
            copiedAt, 0, copiedAt + 1_000, pending = true))
        assertTrue(ClipboardClearPolicy.shouldRecheckOnForeground(
            copiedAt, 30, copiedAt + 31_000, pending = false))
        assertFalse(ClipboardClearPolicy.shouldRecheckOnForeground(
            copiedAt, 30, copiedAt + 1_000, pending = false))
    }

    @Test fun clipboardClearRetryAndRecheckAreBounded() {
        // 读回仍是 OURS：有限次短重试，超过上限停（防无限循环），
        // 靠待补清标记等下次回前台/闹钟
        val max = ClipboardClearPolicy.MAX_CLEAR_RETRIES
        assertTrue(max > 0)
        assertTrue(ClipboardClearPolicy.shouldRetryClear(
            ClipboardClearPolicy.ReadState.OURS, attempt = 0))
        assertTrue(ClipboardClearPolicy.shouldRetryClear(
            ClipboardClearPolicy.ReadState.OURS, attempt = max - 1))
        assertFalse(ClipboardClearPolicy.shouldRetryClear(
            ClipboardClearPolicy.ReadState.OURS, attempt = max))
        assertFalse(ClipboardClearPolicy.shouldRetryClear(
            ClipboardClearPolicy.ReadState.OURS, attempt = max + 5))
        // 已空/他人内容不重试；读不到不盲重试、走有界复查
        assertFalse(ClipboardClearPolicy.shouldRetryClear(
            ClipboardClearPolicy.ReadState.EMPTY, attempt = 0))
        assertFalse(ClipboardClearPolicy.shouldRetryClear(
            ClipboardClearPolicy.ReadState.OTHER, attempt = 0))
        assertFalse(ClipboardClearPolicy.shouldRetryClear(
            ClipboardClearPolicy.ReadState.UNREADABLE, attempt = 0))
        assertTrue(ClipboardClearPolicy.shouldRecheckAfterUnreadable(0))
        assertTrue(ClipboardClearPolicy.shouldRecheckAfterUnreadable(max - 1))
        assertFalse(ClipboardClearPolicy.shouldRecheckAfterUnreadable(max))
        assertFalse(ClipboardClearPolicy.shouldRecheckAfterUnreadable(max + 5))
    }

    @Test fun clipboardSensitiveMarkingCoversSecretsAlways() {
        // 保密内容恒打敏感标记，设置关掉也不影响
        assertTrue(ClipboardSensitivePolicy.shouldMark(
            isSecret = true, markNonSecret = true))
        assertTrue(ClipboardSensitivePolicy.shouldMark(
            isSecret = true, markNonSecret = false))
        // 非保密字段默认打、设置关闭才不打
        assertTrue(ClipboardSensitivePolicy.shouldMark(
            isSecret = false, markNonSecret = true))
        assertFalse(ClipboardSensitivePolicy.shouldMark(
            isSecret = false, markNonSecret = false))
        // 字段保密口径：密码/二次验证本质保密，
        // 账号开了保密开关也算，普通账号不算
        assertTrue(ClipboardSensitivePolicy.isSecretField(
            FieldItem(type = FieldTypes.PASSWORD, secret = false)))
        assertTrue(ClipboardSensitivePolicy.isSecretField(
            FieldItem(type = FieldTypes.TOTP, secret = false)))
        assertTrue(ClipboardSensitivePolicy.isSecretField(
            FieldItem(type = FieldTypes.TEXT, secret = true)))
        assertTrue(ClipboardSensitivePolicy.isSecretField(
            FieldItem(type = FieldTypes.USERNAME, secret = true)))
        assertFalse(ClipboardSensitivePolicy.isSecretField(
            FieldItem(type = FieldTypes.USERNAME, secret = false)))
        assertFalse(ClipboardSensitivePolicy.isSecretField(
            FieldItem(type = FieldTypes.URL, secret = false)))
    }

    @Test fun imeVisibleDrivesNavAndHeaderCollapse() {
        assertFalse(ClipboardClearPolicy.imeVisible(0))
        assertTrue(ClipboardClearPolicy.imeVisible(1))
        assertTrue(ClipboardClearPolicy.imeVisible(900))
    }

    @Test fun keyboardVisibleByWindowShrinkNotImeInset() {
        // 根因回归：未开 edge-to-edge + adjustResize 时 IME inset 恒为 0，
        // 必须靠窗口被键盘压矮判定（v1.2.0 真机截图页头/底栏没收起）
        val minShrink = 360 // 120dp @3x
        // 基线 2400，键盘弹起压到 1500：可见
        assertTrue(KeyboardVisibilityPolicy.isVisible(2400, 1500, minShrink))
        // 无键盘 / 导航栏显隐级小变化：不可见
        assertFalse(KeyboardVisibilityPolicy.isVisible(2400, 2400, minShrink))
        assertFalse(KeyboardVisibilityPolicy.isVisible(2400, 2320, minShrink))
        // 矮窗口（横屏基线 1080）键盘压到 620：15% 阈值 162，仍判可见
        assertTrue(KeyboardVisibilityPolicy.isVisible(1080, 620, minShrink))
        // 未测得基线时不误判
        assertFalse(KeyboardVisibilityPolicy.isVisible(0, 1500, minShrink))
        assertFalse(KeyboardVisibilityPolicy.isVisible(2400, 0, minShrink))
    }

    @Test fun keyboardBaselineResetsOnWidthChange() {
        // 同宽度：基线只涨不跌（键盘压矮不污染无键盘基线）
        assertEquals(1080 to 2400, KeyboardVisibilityPolicy
            .updatedBaseline(1080, 2400, 1080, 1500))
        assertEquals(1080 to 2400, KeyboardVisibilityPolicy
            .updatedBaseline(1080, 2300, 1080, 2400))
        // 旋转/分屏宽度变化：以当前高度重起基线，不把横屏矮窗口当键盘
        assertEquals(2400 to 1080, KeyboardVisibilityPolicy
            .updatedBaseline(1080, 2400, 2400, 1080))
    }

    // ---------- v1.2.0：归档 / 老旧密码+忽略 / 口令短语+历史 / 自动备份 ----------

    private fun recWithPw(title: String, pw: String,
                          updatedAt: Long = System.currentTimeMillis(),
                          passwordChangedAt: Long = updatedAt) =
        VaultRecord(title = title, updatedAt = updatedAt,
            createdAt = updatedAt, passwordChangedAt = passwordChangedAt,
            fields = mutableListOf(
                FieldItem.of(FieldTypes.USERNAME, "账号", "u"),
                FieldItem.of(FieldTypes.PASSWORD, "密码", pw)))

    @Test fun archiveExcludesFromActiveAndAudit() {
        val now = System.currentTimeMillis()
        val data = VaultData()
        val weak = recWithPw("弱", "123456", now)
        val keep = recWithPw("好", "Str0ng!Passw0rd#42", now)
        data.records.addAll(listOf(weak, keep))
        assertEquals(1, SecurityAudit.analyze(data, now).weak.size)
        assertTrue(data.setArchived(weak.id, true, now))
        assertEquals(listOf(keep.id), data.activeRecords.map { it.id })
        assertEquals(listOf(weak.id), data.archivedRecords.map { it.id })
        // 归档不进安全检查
        assertEquals(0, SecurityAudit.analyze(data, now).weak.size)
        // 取消归档恢复
        assertTrue(data.setArchived(weak.id, false, now))
        assertEquals(2, data.activeRecords.size)
        // 批量归档只数实际变更
        assertEquals(2, data.setArchivedBatch(
            listOf(weak.id, keep.id), true, now))
        assertEquals(0, data.setArchivedBatch(
            listOf(weak.id, keep.id), true, now))
        assertFalse(data.setArchived("不存在", true, now))
    }

    @Test fun archiveAndIgnoresSurviveJsonRoundTripOldDataDefaults() {
        val now = System.currentTimeMillis()
        val data = VaultData()
        val rec = recWithPw("旧账号", "Str0ng!Passw0rd#42", now)
        data.records.add(rec)
        data.setArchived(rec.id, true, now)
        data.auditIgnores.add(SecurityAudit.ignoreKey("weak", rec.id))
        val loaded = VaultData.fromJsonString(data.toJsonString())
        assertEquals(now, loaded.records[0].archivedAt)
        assertTrue(SecurityAudit.ignoreKey("weak", rec.id)
            in loaded.auditIgnores)
        // 老数据（无 archivedAt/passwordChangedAt/auditIgnores）默认未归档，
        // 密码变更时间以 updatedAt 代替
        val old = VaultData.fromJsonString(
            """{"version":2,"records":[{"id":"r1","title":"老","updatedAt":12345,"fields":[]}],"trash":[],"totps":[],"categories":[]}""")
        assertEquals(0L, old.records[0].archivedAt)
        assertEquals(12345L, old.records[0].passwordChangedAt)
        assertTrue(old.auditIgnores.isEmpty())
    }

    @Test fun oldPasswordDetectionAndIgnore() {
        val now = System.currentTimeMillis()
        val day = 24L * 3600 * 1000
        val data = VaultData()
        // 记录最近改过（不 stale），但密码 400 天没换 -> 老旧密码
        val old = recWithPw("老密码", "Str0ng!Passw0rd#42",
            updatedAt = now, passwordChangedAt = now - 400 * day)
        val fresh = recWithPw("新密码", "An0ther!Str0ng#99",
            updatedAt = now, passwordChangedAt = now - 10 * day)
        data.records.addAll(listOf(old, fresh))
        var audit = SecurityAudit.analyze(data, now)
        assertEquals(listOf(old.id), audit.oldPasswords.map { it.id })
        assertTrue(audit.stale.isEmpty())
        val issuesBefore = audit.totalIssues
        val scoreBefore = audit.score!!
        // 忽略后不计数、不扣分，ignoredCount 明示
        data.auditIgnores.add(SecurityAudit.ignoreKey("oldpw", old.id))
        audit = SecurityAudit.analyze(data, now)
        assertTrue(audit.oldPasswords.isEmpty())
        assertEquals(issuesBefore - 1, audit.totalIssues)
        assertTrue(audit.score!! >= scoreBefore)
        assertEquals(1, audit.ignoredCount)
    }

    @Test fun applyEditTracksPasswordChangeOnly() {
        val now = System.currentTimeMillis()
        val data = VaultData()
        val rec = recWithPw("账号", "Old!Passw0rd#1",
            updatedAt = now - 1000, passwordChangedAt = now - 1000)
        data.records.add(rec)
        // 只改标题：密码变更时间不动
        val edit1 = rec.deepCopy(); edit1.title = "新标题"
        data.applyEdit(edit1, historyEnabled = false, now = now)
        assertEquals(now - 1000, data.records[0].passwordChangedAt)
        // 改密码：刷新
        val edit2 = data.records[0].deepCopy()
        edit2.fields.first { it.type == FieldTypes.PASSWORD }.value =
            "New!Passw0rd#2"
        data.applyEdit(edit2, historyEnabled = false, now = now + 5000)
        assertEquals(now + 5000, data.records[0].passwordChangedAt)
        // 编辑归档记录不顺带取消归档
        data.setArchived(rec.id, true, now)
        val edit3 = data.records[0].deepCopy(); edit3.title = "再改"
        data.applyEdit(edit3, historyEnabled = false, now = now + 9000)
        assertTrue(data.records[0].archivedAt > 0)
    }

    @Test fun passphraseShapeAndWordList() {
        assertTrue(PasswordGen.passphraseWords.size >= 200)
        assertEquals(PasswordGen.passphraseWords.size,
            PasswordGen.passphraseWords.toSet().size)
        val phrase = PasswordGen.generatePassphrase(5, true, true)
        val parts = phrase.split("-")
        assertEquals(6, parts.size)
        assertTrue(parts.last().length == 1 && parts.last()[0].isDigit())
        parts.dropLast(1).forEach { w ->
            assertTrue(w[0].isUpperCase())
            assertTrue(w.lowercase() in PasswordGen.passphraseWords)
        }
        val plain = PasswordGen.generatePassphrase(3, false, false)
        assertEquals(3, plain.split("-").size)
        // 词数钳制 3..10
        assertEquals(10, PasswordGen.generatePassphrase(99, false, false)
            .split("-").size)
        assertEquals(3, PasswordGen.generatePassphrase(1, false, false)
            .split("-").size)
    }

    @Test fun genHistoryInMemoryLimitAndClear() {
        GenHistory.clear()
        assertTrue(GenHistory.isEmpty())
        repeat(15) { GenHistory.add("pw-$it") }
        assertEquals(GenHistory.LIMIT, GenHistory.list().size)
        assertEquals("pw-14", GenHistory.list().first())
        GenHistory.add("pw-14")
        assertEquals(1, GenHistory.list().count { it == "pw-14" })
        GenHistory.add("")
        assertEquals(GenHistory.LIMIT, GenHistory.list().size)
        GenHistory.clear()
        assertTrue(GenHistory.isEmpty())
    }

    @Test fun autoBackupNamingAndRotation() {
        val name = AutoBackupFiles.fileName(1_700_000_000_000L, 42)
        assertTrue(AutoBackupFiles.isAutoBackupName(name))
        assertTrue(name.endsWith("-r42.mbx"))
        assertFalse(AutoBackupFiles.isAutoBackupName("mixia-backup.mbx"))
        assertFalse(AutoBackupFiles.isAutoBackupName("照片.jpg"))
        val existing = (1..8).map {
            "mixia-auto-2026120$it-100000-r$it.mbx"
        } + listOf("用户自己的文件.txt", "mixia-backup-20261201-1000.mbx")
        val delete = AutoBackupFiles.toDelete(existing, keep = 5)
        assertEquals(3, delete.size)
        assertTrue(delete.all { AutoBackupFiles.isAutoBackupName(it) })
        assertEquals(
            listOf("mixia-auto-20261201-100000-r1.mbx",
                "mixia-auto-20261202-100000-r2.mbx",
                "mixia-auto-20261203-100000-r3.mbx"), delete)
        assertTrue(AutoBackupFiles.toDelete(existing.take(3)).isEmpty())
    }

    @Test fun masterPasswordHintNormalizeAndValidate() {
        assertEquals("", MasterPasswordHint.normalize(null))
        assertEquals("", MasterPasswordHint.normalize("   "))
        assertEquals("老地方那句", MasterPasswordHint.normalize("  老地方那句  "))
        assertEquals(MasterPasswordHint.MAX_LENGTH,
            MasterPasswordHint.normalize("提".repeat(150)).length)
        // 空提示合法（不设置）；正常提示合法
        assertNull(MasterPasswordHint.validate("", "correct horse 9"))
        assertNull(MasterPasswordHint.validate("老地方那句", "correct horse 9"))
        // 提示等于或包含主密码必须拦截（明文落盘）
        assertNotNull(MasterPasswordHint.validate(
            "correct horse 9", "correct horse 9"))
        assertNotNull(MasterPasswordHint.validate(
            "密码是 correct horse 9 哦", "correct horse 9"))
    }

    @Test fun fieldTemplatesAndSecretToggle() {
        // 模板：常用 5 种 + 自定义
        assertEquals(listOf(FieldTypes.USERNAME, FieldTypes.PASSWORD,
            FieldTypes.URL, FieldTypes.TOTP, FieldTypes.NOTE,
            FieldTypes.TEXT), FieldTypes.addable)
        // 默认初值按类型：密码/二次验证保密，账号/链接/备注/自定义不保密
        assertTrue(FieldItem.of(FieldTypes.PASSWORD).secret)
        assertTrue(FieldItem.of(FieldTypes.TOTP).secret)
        assertFalse(FieldItem.of(FieldTypes.USERNAME).secret)
        assertFalse(FieldItem.of(FieldTypes.URL).secret)
        assertFalse(FieldItem.of(FieldTypes.NOTE).secret)
        assertFalse(FieldItem.of(FieldTypes.TEXT).secret)
        // 账号可单独开/关保密（账号那么多，不能一刀切）
        val account = FieldItem.of(FieldTypes.USERNAME, "账号", "du")
        assertTrue(account.withSecret(true).secret)
        assertFalse(account.withSecret(true).withSecret(false).secret)
        // 本质保密关不掉，防误关露明文
        assertTrue(FieldItem.of(FieldTypes.PASSWORD).withSecret(false).secret)
        assertTrue(FieldItem.of(FieldTypes.TOTP).withSecret(false).secret)
        // 自定义文本开保密后可关，值不变
        val custom = FieldItem.of(FieldTypes.TEXT, "身份证", "110").copy(secret = true)
        assertTrue(custom.secret)
        val opened = custom.withSecret(false)
        assertEquals(FieldTypes.TEXT, opened.type)
        assertFalse(opened.secret)
        assertEquals("110", opened.value)
    }
    @Test fun passwordReminderPolicyDueAndNormalize() {
        val day = 24L * 3600 * 1000
        val now = 1_800_000_000_000L
        // 默认关闭不打扰，损坏值归一为关闭
        assertEquals(0, PasswordReminderPolicy.DEFAULT_DAYS)
        assertEquals(0, PasswordReminderPolicy.normalize(99))
        assertEquals(listOf(0, 7, 14, 30), PasswordReminderPolicy.options)
        // 关闭永不到期
        assertFalse(PasswordReminderPolicy.isDue(0, 0L, now))
        assertFalse(PasswordReminderPolicy.isDue(0, now - 365 * day, now))
        // 未到期 / 刚到期边界（严格大于周期才到期）
        assertFalse(PasswordReminderPolicy.isDue(14, now - 13 * day, now))
        assertFalse(PasswordReminderPolicy.isDue(14, now - 14 * day, now))
        assertTrue(PasswordReminderPolicy.isDue(14, now - 14 * day - 1, now))
        assertTrue(PasswordReminderPolicy.isDue(7, now - 8 * day, now))
        assertTrue(PasswordReminderPolicy.isDue(30, now - 31 * day, now))
        // 从未手输记录视为到期；时钟调回过去不误触发
        assertTrue(PasswordReminderPolicy.isDue(14, 0L, now))
        assertFalse(PasswordReminderPolicy.isDue(14, now + day, now))
    }

    @Test fun smartPasteLabeledBlock() {
        val r = SmartPaste.parse("""
            微信
            账号：du_liu
            密码：P@ss w0rd!
            链接：https://example.com/login
            备注：主号，别外借
            明年三月到期
        """.trimIndent())
        val byType = r.items.associateBy { it.type }
        assertEquals("微信", byType[SmartPaste.TITLE]?.value)
        assertEquals("du_liu", byType[FieldTypes.USERNAME]?.value)
        assertEquals("P@ss w0rd!", byType[FieldTypes.PASSWORD]?.value)
        assertTrue(byType[FieldTypes.PASSWORD]!!.secret)
        assertEquals("https://example.com/login",
            byType[FieldTypes.URL]?.value)
        // 备注与识别不了的行合并进备注，一字不丢
        val note = byType[FieldTypes.NOTE]?.value ?: ""
        assertTrue(note.contains("主号，别外借"))
        assertTrue(note.contains("明年三月到期"))
        // 保密项预览打码，不露明文
        assertFalse(byType[FieldTypes.PASSWORD]!!.previewValue()
            .contains("P@ss"))
    }

    @Test fun smartPasteSameLineAndCustomFields() {
        val r = SmartPaste.parse(
            "账号: abc 密码: Xy9!zz 手机号：13800138000 恢复码：ABCD-1234")
        val values = r.items.map { it.label to it.value }
        assertTrue(values.contains("账号" to "abc"))
        assertTrue(values.contains("密码" to "Xy9!zz"))
        assertTrue(values.contains("手机号" to "13800138000"))
        val recovery = r.items.first { it.label == "恢复码" }
        assertTrue(recovery.secret)
    }

    @Test fun smartPasteOtpauthAndBareLines() {
        val secret = "JBSWY3DPEHPK3PXP"
        val r = SmartPaste.parse(
            "otpauth://totp/GitHub:du?secret=$secret&issuer=GitHub" +
                "&digits=8&period=60&algorithm=SHA256\n" +
                "du@example.com\nwww.example.org")
        val totp = r.items.first { it.type == FieldTypes.TOTP }
        assertEquals(secret, totp.value)
        assertEquals(8, totp.totpDigits)
        assertEquals(60, totp.totpPeriod)
        assertEquals("SHA256", totp.totpAlgorithm)
        assertEquals("GitHub",
            r.items.first { it.isTitle }.value)
        // otpauth 账号与裸邮箱都保留（不同值不去重误删）
        assertTrue(r.items.any {
            it.type == FieldTypes.USERNAME && it.value == "du" })
        assertTrue(r.items.any {
            it.type == FieldTypes.USERNAME && it.label == "邮箱" })
        assertTrue(r.items.any {
            it.type == FieldTypes.URL &&
                it.value == "https://www.example.org" })
    }

    @Test fun smartPasteTotpKeyAndGarbageToNote() {
        val r = SmartPaste.parse(
            "二次验证密钥：JBSW Y3DP EHPK 3PXP\n随便一句话没有标签")
        val totp = r.items.first { it.type == FieldTypes.TOTP }
        assertEquals("JBSWY3DPEHPK3PXP", totp.value)
        assertTrue(r.items.any {
            it.type == FieldTypes.NOTE &&
                it.value.contains("随便一句话") })
        // 空文本与纯空白不产生条目
        assertTrue(SmartPaste.parse("").isEmpty)
        assertTrue(SmartPaste.parse("  \n \n").isEmpty)
    }

    @Test fun favoriteOnlyEditNoHistoryNoUpdatedAt() {
        val data = VaultData()
        val rec = recordWithPassword("pw").apply { updatedAt = 500 }
        data.records.add(rec)
        val edited = rec.deepCopy().apply { favorite = true }
        assertFalse(data.applyEdit(edited, historyEnabled = true, now = 9000))
        assertTrue(data.records[0].favorite)
        assertEquals(500L, data.records[0].updatedAt)
        assertTrue(data.records[0].history.isEmpty())
    }

    @Test fun reservedCategoryIdRemapped() {
        val json = """{"version":2,"categories":[
            {"id":"fav","name":"金融","icon":"x","color":0},
            {"id":"archived","name":"工作","icon":"x","color":0}],
            "records":[{"id":"r1","title":"a","categoryId":"fav",
            "fields":[]},{"id":"r2","title":"b",
            "categoryId":"archived","fields":[]}],
            "trash":[],"totps":[]}"""
        val d = VaultData.fromJsonString(json)
        assertTrue(d.categories.none { it.id == "fav" || it.id == "archived" })
        // 记录引用同步重映射到新分类 id，不丢归属
        assertEquals(d.categories[0].id, d.records[0].categoryId)
        assertEquals(d.categories[1].id, d.records[1].categoryId)
    }

    @Test fun navRestoreClearWipesDraftAndResetsPages() {
        val draft = VaultRecord(title = "t", fields = mutableListOf(
            FieldItem.of(FieldTypes.PASSWORD, value = "secret-value")))
        NavRestore.tabOrdinal = 3
        NavRestore.toolPage = "security"
        NavRestore.detailId = "r1"
        NavRestore.quickViewId = "r2"
        NavRestore.showEditor = true
        NavRestore.editingOriginal = draft.deepCopy()
        NavRestore.editingDraft = draft
        NavRestore.vaultFilter = "fav"
        NavRestore.vaultQuery = "q"
        NavRestore.vaultIncludeSecret = true
        NavRestore.vaultScrollIndex = 9
        NavRestore.settingsSub = "backup"
        NavRestore.totpShowAdd = true
        NavRestore.totpEditingId = "t1"
        NavRestore.vaultSelecting = true
        NavRestore.vaultSelectedIds = listOf("r1")
        NavRestore.editorSmartPasteOpen = true
        NavRestore.smartPasteText = "secret text"
        NavRestore.scanTarget = "totp"
        NavRestore.pendingScanContents = "otpauth://secret"
        // 锁定路径调用 clear：全部页面状态复位、草稿明文置空
        NavRestore.clear()
        assertEquals(0, NavRestore.tabOrdinal)
        assertNull(NavRestore.toolPage)
        assertNull(NavRestore.detailId)
        assertNull(NavRestore.quickViewId)
        assertFalse(NavRestore.showEditor)
        assertNull(NavRestore.editingOriginal)
        assertNull(NavRestore.editingDraft)
        assertEquals("", draft.fields[0].value)
        assertNull(NavRestore.vaultFilter)
        assertEquals("", NavRestore.vaultQuery)
        assertFalse(NavRestore.vaultIncludeSecret)
        assertEquals(0, NavRestore.vaultScrollIndex)
        assertNull(NavRestore.settingsSub)
        assertFalse(NavRestore.totpShowAdd)
        assertNull(NavRestore.totpEditingId)
        assertFalse(NavRestore.vaultSelecting)
        assertTrue(NavRestore.vaultSelectedIds.isEmpty())
        assertFalse(NavRestore.editorSmartPasteOpen)
        assertEquals("", NavRestore.smartPasteText)
        assertNull(NavRestore.scanTarget)
        assertNull(NavRestore.pendingScanContents)
    }
}
