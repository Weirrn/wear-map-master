package com.stillecho.wearmap.privacy

import android.content.Context
import androidx.core.content.edit

enum class PrivacyDecision {
    NotDecided,
    Accepted,
    Declined,
}

class PrivacyPreferences(context: Context) {
    private val preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun readDecision(): PrivacyDecision = when (preferences.getString(KEY_DECISION, null)) {
        VALUE_ACCEPTED -> PrivacyDecision.Accepted
        VALUE_DECLINED -> PrivacyDecision.Declined
        else -> PrivacyDecision.NotDecided
    }

    fun writeDecision(decision: PrivacyDecision) {
        val value = when (decision) {
            PrivacyDecision.NotDecided -> null
            PrivacyDecision.Accepted -> VALUE_ACCEPTED
            PrivacyDecision.Declined -> VALUE_DECLINED
        }
        preferences.edit {
            if (value == null) remove(KEY_DECISION) else putString(KEY_DECISION, value)
        }
    }

    private companion object {
        const val FILE_NAME = "privacy"
        const val KEY_DECISION = "amap_privacy_decision"
        const val VALUE_ACCEPTED = "accepted"
        const val VALUE_DECLINED = "declined"
    }
}
