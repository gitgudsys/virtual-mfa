package com.tools.virtualmfa.ui

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.tools.virtualmfa.R
import com.tools.virtualmfa.data.Account
import com.tools.virtualmfa.data.OtpType
import com.tools.virtualmfa.databinding.ItemAccountBinding
import com.tools.virtualmfa.otp.Base32
import com.tools.virtualmfa.otp.Otp

class AccountAdapter(
    private val onClick: (Account) -> Unit,
    private val onLongClick: (Account) -> Unit,
    private val onNext: (Account) -> Unit
) : ListAdapter<Account, AccountAdapter.VH>(DIFF) {

    private val secretCache = HashMap<String, ByteArray>()
    private val codeCache = HashMap<String, String>()

    inner class VH(val b: ItemAccountBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemAccountBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val a = getItem(position)
        val b = holder.b
        b.tvIssuer.text = a.displayName
        b.tvLabel.text = if (a.issuer.isNotBlank()) {
            a.label
        } else if (a.type == OtpType.HOTP) {
            b.root.context.getString(R.string.hotp_counter, a.counter)
        } else {
            b.root.context.getString(R.string.totp_info, a.algorithm.name, a.period)
        }
        val avatarChar = a.displayName.trim().firstOrNull()?.uppercaseChar() ?: '?'
        b.avatar.text = avatarChar.toString()
        val colors = intArrayOf(
            R.color.avatar_1, R.color.avatar_2, R.color.avatar_3, R.color.avatar_4,
            R.color.avatar_5, R.color.avatar_6, R.color.avatar_7, R.color.avatar_8
        )
        val colorIdx = Math.floorMod(a.displayName.hashCode(), colors.size)
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ContextCompat.getColor(b.root.context, colors[colorIdx]))
        }
        b.avatar.background = bg

        if (a.type == OtpType.HOTP) {
            b.ring.visibility = View.GONE
            b.btnNext.visibility = View.VISIBLE
            b.btnNext.setOnClickListener { onNext(a) }
        } else {
            b.ring.visibility = View.VISIBLE
            b.ring.periodSeconds = a.period
            b.btnNext.visibility = View.GONE
        }

        updateCode(holder, a)
        b.root.setOnClickListener { onClick(a) }
        b.root.setOnLongClickListener { onLongClick(a); true }
    }

    override fun onBindViewHolder(holder: VH, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_CODE)) {
            updateCode(holder, getItem(position))
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    private fun updateCode(holder: VH, a: Account) {
        val code = codeCache[a.id] ?: computeCode(a, System.currentTimeMillis())
        holder.b.tvCode.text = formatCode(code, a.digits)
    }

    fun refreshCodes() {
        val now = System.currentTimeMillis()
        currentList.forEachIndexed { i, a ->
            val code = computeCode(a, now)
            if (codeCache[a.id] != code) {
                codeCache[a.id] = code
                notifyItemChanged(i, PAYLOAD_CODE)
            }
        }
    }

    fun currentCode(a: Account): String = computeCode(a, System.currentTimeMillis())

    private fun computeCode(a: Account, now: Long): String {
        val key = secretCache.getOrPut(a.id) { Base32.decode(a.secret) }
        return if (a.type == OtpType.TOTP) {
            Otp.totp(key, now, a.period, a.digits, a.algorithm)
        } else {
            Otp.hotp(key, a.counter, a.digits, a.algorithm)
        }
    }

    private fun formatCode(code: String, digits: Int): String =
        if (digits == 8 && code.length == 8) code.substring(0, 4) + " " + code.substring(4)
        else if (code.length == 6) code.substring(0, 3) + " " + code.substring(3)
        else code

    companion object {
        private const val PAYLOAD_CODE = "code"

        private val DIFF = object : DiffUtil.ItemCallback<Account>() {
            override fun areItemsTheSame(oldItem: Account, newItem: Account): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: Account, newItem: Account): Boolean =
                oldItem == newItem
        }
    }
}