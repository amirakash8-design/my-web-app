package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class HazariStorage(context: Context) {

    private val prefs = context.getSharedPreferences("hazari_pro_prefs", Context.MODE_PRIVATE)

    fun saveWallet(wallet: WalletState) {
        runCatching {
            prefs.edit()
                .putString("usdt_balance", wallet.usdtBalance.toString())
                .putString("bdt_balance", wallet.bdtBalance.toString())
                .apply()
        }
    }

    fun loadWallet(): WalletState {
        val usdt = prefs.getString("usdt_balance", null)?.toDoubleOrNull() ?: 25.00
        val bdt = prefs.getString("bdt_balance", null)?.toDoubleOrNull() ?: 500.00
        return WalletState(usdtBalance = usdt, bdtBalance = bdt)
    }

    fun saveSoundEnabled(enabled: Boolean) {
        runCatching { prefs.edit().putBoolean("sound_enabled", enabled).apply() }
    }

    fun loadSoundEnabled(): Boolean = prefs.getBoolean("sound_enabled", true)

    fun saveUser(user: UserProfile?) {
        runCatching {
            val ed = prefs.edit()
            if (user == null) {
                ed.remove("user_name").remove("user_email").remove("user_guest")
            } else {
                ed.putString("user_name", user.name)
                ed.putString("user_email", user.email ?: "")
                ed.putBoolean("user_guest", user.isGuest)
            }
            ed.apply()
        }
    }

    fun loadUser(): UserProfile? {
        val name = prefs.getString("user_name", null) ?: return null
        val email = prefs.getString("user_email", null)?.takeIf { it.isNotBlank() }
        val isGuest = prefs.getBoolean("user_guest", true)
        return UserProfile(name = name, email = email, isGuest = isGuest)
    }

    fun saveAdminSettings(settings: AdminSettings) {
        runCatching {
            prefs.edit()
                .putString("admin_usdt_addr", settings.usdtWalletAddress)
                .putString("admin_bdt_number", settings.bdtPaymentNumber)
                .putString("admin_pin", settings.adminPin)
                .apply()
        }
    }

    fun loadAdminSettings(): AdminSettings {
        val def = AdminSettings()
        return AdminSettings(
            usdtWalletAddress = prefs.getString("admin_usdt_addr", def.usdtWalletAddress) ?: def.usdtWalletAddress,
            bdtPaymentNumber = prefs.getString("admin_bdt_number", def.bdtPaymentNumber) ?: def.bdtPaymentNumber,
            adminPin = prefs.getString("admin_pin", def.adminPin) ?: def.adminPin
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

    fun clearAllData() {
        runCatching {
            prefs.edit().clear().apply()
        }
    }
}
