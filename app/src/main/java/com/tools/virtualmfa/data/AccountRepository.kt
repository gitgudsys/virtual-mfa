package com.tools.virtualmfa.data

import android.content.Context
import com.tools.virtualmfa.crypto.KeystoreManager
import java.io.File

class AccountRepository private constructor(context: Context) {
    private val file = File(context.filesDir, "accounts.dat")
    private val accounts = mutableListOf<Account>()

    init {
        load()
    }

    @Synchronized
    private fun load() {
        accounts.clear()
        if (!file.exists()) return
        runCatching {
            val json = String(KeystoreManager.decrypt(file.readBytes()), Charsets.UTF_8)
            accounts.addAll(AccountJson.deserialize(json))
        }
    }

    @Synchronized
    private fun persist() {
        val json = AccountJson.serialize(accounts)
        file.writeBytes(KeystoreManager.encrypt(json.toByteArray(Charsets.UTF_8)))
    }

    @Synchronized
    fun all(): List<Account> = accounts.toList()

    @Synchronized
    fun get(id: String): Account? = accounts.find { it.id == id }

    @Synchronized
    fun add(account: Account): Account {
        val a = account.copy(sortIndex = nextSortIndex())
        accounts.add(a)
        persist()
        return a
    }

    @Synchronized
    fun update(account: Account) {
        val i = accounts.indexOfFirst { it.id == account.id }
        if (i >= 0) {
            accounts[i] = account
            persist()
        }
    }

    @Synchronized
    fun delete(id: String) {
        accounts.removeAll { it.id == id }
        persist()
    }

    @Synchronized
    fun incrementCounter(id: String): Account? {
        val i = accounts.indexOfFirst { it.id == id }
        if (i < 0) return null
        val a = accounts[i].copy(counter = accounts[i].counter + 1)
        accounts[i] = a
        persist()
        return a
    }

    @Synchronized
    fun replaceAll(list: List<Account>) {
        accounts.clear()
        accounts.addAll(list.map { it.copy(sortIndex = nextSortIndex()) })
        persist()
    }

    @Synchronized
    fun merge(list: List<Account>): Int {
        var added = 0
        for (a in list) {
            val dup = accounts.any { it.secret == a.secret && it.label == a.label && it.issuer == a.issuer }
            if (!dup) {
                accounts.add(a.copy(sortIndex = nextSortIndex()))
                added++
            }
        }
        if (added > 0) persist()
        return added
    }

    private fun nextSortIndex(): Int = (accounts.maxOfOrNull { it.sortIndex } ?: -1) + 1

    companion object {
        @Volatile
        private var instance: AccountRepository? = null

        fun get(context: Context): AccountRepository =
            instance ?: synchronized(this) {
                instance ?: AccountRepository(context.applicationContext).also { instance = it }
            }
    }
}