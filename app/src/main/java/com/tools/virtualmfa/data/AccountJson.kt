package com.tools.virtualmfa.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object AccountJson {

    fun toJson(a: Account): JSONObject = JSONObject().apply {
        put("id", a.id)
        put("issuer", a.issuer)
        put("label", a.label)
        put("secret", a.secret)
        put("type", a.type.name)
        put("algorithm", a.algorithm.name)
        put("digits", a.digits)
        put("period", a.period)
        put("counter", a.counter)
        put("sortIndex", a.sortIndex)
        put("createdAt", a.createdAt)
    }

    fun fromJson(o: JSONObject): Account = Account(
        id = o.optString("id").ifEmpty { UUID.randomUUID().toString() },
        issuer = o.optString("issuer"),
        label = o.optString("label"),
        secret = o.getString("secret"),
        type = if (o.optString("type").equals("HOTP", ignoreCase = true)) OtpType.HOTP else OtpType.TOTP,
        algorithm = OtpAlgorithm.fromName(o.optString("algorithm")),
        digits = o.optInt("digits", 6),
        period = o.optInt("period", 30),
        counter = o.optLong("counter", 0),
        sortIndex = o.optInt("sortIndex", 0),
        createdAt = o.optLong("createdAt", System.currentTimeMillis())
    )

    fun serialize(accounts: List<Account>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("accounts", JSONArray().apply { accounts.forEach { put(toJson(it)) } })
        return root.toString()
    }

    fun deserialize(json: String): List<Account> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("accounts") ?: JSONArray()
        return (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
    }
}