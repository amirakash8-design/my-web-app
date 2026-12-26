package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class HazariStorage(private val context: Context) {

    private val prefs = context.getSharedPreferences("hazari_pro_prefs", Context.MODE_PRIVATE)

    fun saveWallet(wallet: WalletState) {
        runCatching {
            val syncedBdt = WalletLimits.usdtToBdt(wallet.usdtBalance)
            val ed = prefs.edit()
                .putString("usdt_balance", wallet.usdtBalance.toString())
                .putString("bdt_balance", syncedBdt.toString())
                .putBoolean("wallet_zero_default_migrated", true)
            if (wallet.activeCurrency.isNullOrBlank()) {
                ed.remove("active_currency")
            } else {
                ed.putString("active_currency", wallet.activeCurrency)
            }
            ed.apply()
        }
    }

    fun loadWallet(): WalletState {
        val rawUsdt = prefs.getString("usdt_balance", null)?.toDoubleOrNull()
        val activeCurrency = prefs.getString("active_currency", null)?.takeIf { it == "USDT" || it == "BDT" }
        val migrated = prefs.getBoolean("wallet_zero_default_migrated", false)
        var usdt = rawUsdt ?: 0.00

        if (!migrated) {
            val hasApprovedDeposit = loadDeposits().any { it.status == DepositStatus.APPROVED }
            if (rawUsdt == 25.00 && activeCurrency == null && !hasApprovedDeposit) {
                usdt = 0.00
                prefs.edit()
                    .putString("usdt_balance", "0.0")
                    .putString("bdt_balance", "0.0")
                    .putBoolean("wallet_zero_default_migrated", true)
                    .apply()
            } else {
                prefs.edit().putBoolean("wallet_zero_default_migrated", true).apply()
            }
        }

        return WalletState(
            usdtBalance = usdt,
            bdtBalance = WalletLimits.usdtToBdt(usdt),
            activeCurrency = activeCurrency
        )
    }

    fun saveSoundEnabled(enabled: Boolean) {
        runCatching { prefs.edit().putBoolean("sound_enabled", enabled).apply() }
    }

    fun loadSoundEnabled(): Boolean = prefs.getBoolean("sound_enabled", true)

    fun saveUser(user: UserProfile?) {
        runCatching {
            val ed = prefs.edit()
            if (user == null) {
                ed.remove("user_name")
                    .remove("user_email")
                    .remove("user_phone")
                    .remove("user_guest")
                    .remove("user_country")
                    .remove("user_country_flag")
                    .remove("user_photo_path")
                    .remove("user_referral_code")
                    .remove("user_referred_by_code")
            } else {
                ed.putString("user_name", user.name)
                ed.putString("user_email", user.email ?: "")
                val cleanPhone = user.phone?.let { AdminConfig.normalizePhone(it) }.orEmpty()
                if (cleanPhone.isBlank()) ed.remove("user_phone") else ed.putString("user_phone", cleanPhone)
                ed.putBoolean("user_guest", user.isGuest)
                ed.putString("user_country", user.country)
                ed.putString("user_country_flag", user.countryFlag)
                ed.putString("user_photo_path", user.photoPath ?: "")
                ed.putString("user_referral_code", user.referralCode)
                if (user.referredByCode.isNullOrBlank()) {
                    ed.remove("user_referred_by_code")
                } else {
                    ed.putString("user_referred_by_code", user.referredByCode)
                }
            }
            ed.apply()
        }
    }

    fun loadUser(): UserProfile? {
        val name = prefs.getString("user_name", null) ?: return null
        val email = prefs.getString("user_email", null)?.takeIf { it.isNotBlank() }
        val phone = prefs.getString("user_phone", null)?.takeIf { it.isNotBlank() }?.let { AdminConfig.normalizePhone(it) }
        val isGuest = prefs.getBoolean("user_guest", true)
        val country = prefs.getString("user_country", "Bangladesh")?.takeIf { it.isNotBlank() } ?: "Bangladesh"
        val countryFlag = prefs.getString("user_country_flag", "\uD83C\uDDE7\uD83C\uDDE9")?.takeIf { it.isNotBlank() } ?: "\uD83C\uDDE7\uD83C\uDDE9"
        val photoPath = prefs.getString("user_photo_path", null)?.takeIf { it.isNotBlank() && File(it).exists() }
        val referralCode = prefs.getString("user_referral_code", "")?.takeIf { it.isNotBlank() }
            ?: getOrCreateReferralCode(accountKeyFor(name, email, isGuest, phone))
        val referredByCode = prefs.getString("user_referred_by_code", null)?.takeIf { it.isNotBlank() }
        return UserProfile(
            name = name,
            email = email,
            isGuest = isGuest,
            country = country,
            countryFlag = countryFlag,
            photoPath = photoPath,
            referralCode = referralCode,
            referredByCode = referredByCode,
            phone = phone
        )
    }

    private fun accountKeyFor(name: String, email: String?, isGuest: Boolean, phone: String? = null): String {
        val cleanPhone = phone?.let { AdminConfig.normalizePhone(it) }?.takeIf { it.isNotBlank() }
        if (!cleanPhone.isNullOrBlank()) return "phone:$cleanPhone"
        val cleanEmail = email?.trim()?.lowercase()
        return if (!cleanEmail.isNullOrBlank()) cleanEmail
        else if (isGuest) "guest:${name.trim().lowercase()}"
        else "user:${name.trim().lowercase()}"
    }

    fun loadRegisteredAccounts(): Map<String, RegisteredPhoneAccount> {
        val raw = prefs.getString("registered_phone_accounts", null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, RegisteredPhoneAccount>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                val phone = AdminConfig.normalizePhone(obj.optString("phone", key))
                val name = obj.optString("name", "").trim()
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                if (phone.isNotBlank() && name.isNotBlank()) {
                    result[phone] = RegisteredPhoneAccount(phone = phone, name = name, createdAt = createdAt)
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveRegisteredAccounts(accounts: Map<String, RegisteredPhoneAccount>) {
        runCatching {
            val root = JSONObject()
            for ((k, acc) in accounts) {
                val norm = AdminConfig.normalizePhone(k)
                if (norm.isBlank()) continue
                root.put(
                    norm,
                    JSONObject().apply {
                        put("phone", norm)
                        put("name", acc.name.trim())
                        put("createdAt", acc.createdAt)
                    }
                )
            }
            prefs.edit().putString("registered_phone_accounts", root.toString()).apply()
        }
    }

    fun getOrCreateReferralCode(accountKey: String): String {
        val normalizedKey = accountKey.trim().lowercase()
        val raw = prefs.getString("referral_code_map", null)
        val map = try {
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
        val existing = map.optString(normalizedKey, "").takeIf { it.isNotBlank() }
        if (existing != null) return existing

        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val hash = normalizedKey.hashCode()
        val chars = CharArray(6) { idx ->
            val mix = ((hash ushr (idx * 5)) xor (idx * 17) xor ((System.nanoTime() and 0xFFFF).toInt() ushr idx))
            alphabet[(mix and 0x7FFFFFFF) % alphabet.length]
        }
        val candidate = "HZ-${String(chars)}"
        map.put(normalizedKey, candidate)
        runCatching { prefs.edit().putString("referral_code_map", map.toString()).apply() }
        return candidate
    }

    fun saveReferredByMap(map: Map<String, String>) {
        runCatching {
            val obj = JSONObject()
            for ((k, v) in map) obj.put(k.trim().lowercase(), v.trim().uppercase())
            prefs.edit().putString("referred_by_map", obj.toString()).apply()
        }
    }

    fun loadReferredByMap(): Map<String, String> {
        val raw = prefs.getString("referred_by_map", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (v.isNotBlank()) result[k] = v
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveReferralRecords(records: List<ReferralRecord>) {
        runCatching {
            val arr = JSONArray()
            for (r in records) {
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("referrerCode", r.referrerCode)
                        put("referredUserName", r.referredUserName)
                        put("referredAccountKey", r.referredAccountKey)
                        put("bonusBdt", r.bonusBdt)
                        put("status", r.status.name)
                        put("createdAt", r.createdAt)
                        if (r.rewardedAt != null) put("rewardedAt", r.rewardedAt)
                    }
                )
            }
            prefs.edit().putString("referral_records", arr.toString()).apply()
        }
    }

    fun loadReferralRecords(): List<ReferralRecord> {
        val raw = prefs.getString("referral_records", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ReferralRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val rewardedAt = if (obj.has("rewardedAt") && !obj.isNull("rewardedAt")) obj.getLong("rewardedAt") else null
                list.add(
                    ReferralRecord(
                        id = obj.getString("id"),
                        referrerCode = obj.getString("referrerCode"),
                        referredUserName = obj.getString("referredUserName"),
                        referredAccountKey = obj.getString("referredAccountKey"),
                        bonusBdt = obj.optDouble("bonusBdt", WalletLimits.REFERRAL_BONUS_BDT),
                        status = runCatching { ReferralStatus.valueOf(obj.getString("status")) }.getOrDefault(ReferralStatus.PENDING_DEPOSIT),
                        createdAt = obj.getLong("createdAt"),
                        rewardedAt = rewardedAt
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun savePendingReferralCredits(credits: Map<String, Double>) {
        runCatching {
            val obj = JSONObject()
            for ((code, bdt) in credits) {
                if (bdt > 0.0) obj.put(code.trim().uppercase(), bdt)
            }
            prefs.edit().putString("pending_referral_credits_bdt", obj.toString()).apply()
        }
    }

    fun loadPendingReferralCredits(): Map<String, Double> {
        val raw = prefs.getString("pending_referral_credits_bdt", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optDouble(k, 0.0)
                if (v > 0.0) result[k] = v
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveAdminFeeCollectedBdt(amountBdt: Double) {
        runCatching {
            prefs.edit().putString("admin_fee_collected_bdt", amountBdt.coerceAtLeast(0.0).toString()).apply()
        }
    }

    fun loadAdminFeeCollectedBdt(): Double {
        return prefs.getString("admin_fee_collected_bdt", null)?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }

    fun saveAdminSettings(settings: AdminSettings) {
        runCatching {
            prefs.edit()
                .putString("admin_usdt_addr", settings.usdtWalletAddress)
                .putString("admin_binance_uid", settings.binanceUid.trim())
                .putString("admin_bdt_number", settings.bdtPaymentNumber)
                .putString("admin_bdt_payment_type", BdtPaymentTypes.normalize(settings.bdtPaymentType))
                .putString("admin_pin", settings.adminPin)
                .putBoolean("admin_has_custom_pin", settings.hasCustomPin)
                .putString("admin_lobby_notice", settings.lobbyNotice)
                .apply()
        }
    }

    fun loadAdminSettings(): AdminSettings {
        val def = AdminSettings()
        val storedPin = prefs.getString("admin_pin", def.adminPin) ?: def.adminPin
        val hasCustom = prefs.getBoolean("admin_has_custom_pin", storedPin.isNotBlank() && storedPin != "1234")
        val storedPayType = prefs.getString("admin_bdt_payment_type", def.bdtPaymentType)
        return AdminSettings(
            usdtWalletAddress = prefs.getString("admin_usdt_addr", def.usdtWalletAddress) ?: def.usdtWalletAddress,
            binanceUid = prefs.getString("admin_binance_uid", def.binanceUid)?.trim() ?: def.binanceUid,
            bdtPaymentNumber = prefs.getString("admin_bdt_number", def.bdtPaymentNumber) ?: def.bdtPaymentNumber,
            bdtPaymentType = BdtPaymentTypes.normalize(storedPayType),
            adminPin = if (hasCustom) storedPin else "",
            hasCustomPin = hasCustom,
            lobbyNotice = prefs.getString("admin_lobby_notice", "") ?: ""
        )
    }

    fun saveDeposits(requests: List<DepositRequest>) {
        runCatching {
            val arr = JSONArray()
            for (req in requests) {
                val obj = JSONObject().apply {
                    put("id", req.id)
                    put("userName", req.userName)
                    put("currency", req.currency)
                    put("amount", req.amount)
                    put("txId", req.txId)
                    put("timestamp", req.timestamp)
                    put("status", req.status.name)
                }
                arr.put(obj)
            }
            prefs.edit().putString("deposit_requests", arr.toString()).apply()
        }
    }

    fun loadDeposits(): List<DepositRequest> {
        val raw = prefs.getString("deposit_requests", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<DepositRequest>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    DepositRequest(
                        id = obj.getString("id"),
                        userName = obj.getString("userName"),
                        currency = obj.getString("currency"),
                        amount = obj.getDouble("amount"),
                        txId = obj.getString("txId"),
                        timestamp = obj.getLong("timestamp"),
                        status = DepositStatus.valueOf(obj.getString("status"))
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveWithdraws(requests: List<WithdrawRequest>) {
        runCatching {
            val arr = JSONArray()
            for (req in requests) {
                val obj = JSONObject().apply {
                    put("id", req.id)
                    put("userName", req.userName)
                    put("currency", req.currency)
                    put("method", req.method)
                    put("amount", req.amount)
                    put("destination", req.destination)
                    put("timestamp", req.timestamp)
                    put("status", req.status.name)
                }
                arr.put(obj)
            }
            prefs.edit().putString("withdraw_requests", arr.toString()).apply()
        }
    }

    fun loadWithdraws(): List<WithdrawRequest> {
        val raw = prefs.getString("withdraw_requests", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<WithdrawRequest>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    WithdrawRequest(
                        id = obj.getString("id"),
                        userName = obj.getString("userName"),
                        currency = obj.getString("currency"),
                        method = obj.optString("method", if (obj.getString("currency") == "USDT") "BEP-20" else "bKash"),
                        amount = obj.getDouble("amount"),
                        destination = obj.getString("destination"),
                        timestamp = obj.getLong("timestamp"),
                        status = DepositStatus.valueOf(obj.getString("status"))
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveDailyBonus(accountKey: String, bonus: DailyBonusState) {
        runCatching {
            val raw = prefs.getString("daily_bonus_by_account", null)
            val root = if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
            val entry = JSONObject().apply {
                put("bonusBalance", bonus.bonusBalance)
                put("lastClaimDate", bonus.lastClaimDate)
                put("streakDays", bonus.streakDays)
            }
            root.put(accountKey, entry)
            prefs.edit().putString("daily_bonus_by_account", root.toString()).apply()
        }
    }

    fun loadDailyBonus(accountKey: String, todayDate: String): DailyBonusState {
        return try {
            val raw = prefs.getString("daily_bonus_by_account", null) ?: return DailyBonusState()
            val root = JSONObject(raw)
            val entry = root.optJSONObject(accountKey) ?: return DailyBonusState()
            val balance = entry.optInt("bonusBalance", 0).coerceAtLeast(0)
            val lastClaim = entry.optString("lastClaimDate", "")
            val streak = entry.optInt("streakDays", 0).coerceAtLeast(0)
            DailyBonusState(
                bonusBalance = balance,
                lastClaimDate = lastClaim,
                streakDays = streak,
                claimedToday = lastClaim == todayDate
            )
        } catch (_: Exception) {
            DailyBonusState()
        }
    }

    fun clearAllData() {
        runCatching {
            prefs.edit().clear().apply()
            File(context.filesDir, "profile_avatar.jpg").delete()
        }
    }
}
