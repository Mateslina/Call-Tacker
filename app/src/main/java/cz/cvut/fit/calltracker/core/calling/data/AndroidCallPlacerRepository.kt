package cz.cvut.fit.calltracker.core.calling.data

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.annotation.RequiresPermission
import cz.cvut.fit.calltracker.core.calling.domain.CallPlacerRepository
import cz.cvut.fit.calltracker.core.calling.domain.model.CallAccountItem
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall
import cz.cvut.fit.calltracker.core.calling.util.EmergencyNumberUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidCallPlacerRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : CallPlacerRepository {

    private val telecomManager: TelecomManager?
        get() = context.getSystemService(TelecomManager::class.java)

    @RequiresPermission(Manifest.permission.READ_PHONE_STATE)
    override fun getCallAccounts(): List<CallAccountItem> {
        val telecom = telecomManager ?: return emptyList()

        return telecom.callCapablePhoneAccounts
            .mapNotNull { handle ->
                val account = telecom.getPhoneAccount(handle) ?: return@mapNotNull null

                val label = account.label
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
                    ?: account.address
                        ?.schemeSpecificPart
                        ?.takeIf { it.isNotBlank() }
                    ?: handle.id
                        ?.takeIf { it.isNotBlank() }
                    ?: "SIM"

                CallAccountItem(
                    handle = handle,
                    label = label,
                    address = account.address?.schemeSpecificPart
                )
            }
            .distinctBy { accountKey(it.handle) }
    }

    @RequiresPermission(Manifest.permission.READ_PHONE_STATE)
    override fun prepareCall(number: String): PreparedCall {
        if (EmergencyNumberUtils.isEmergencyNumber(context, number)) {
            return PreparedCall.Emergency
        }

        val accounts = getCallAccounts()

        return when {
            accounts.size <= 1 -> PreparedCall.Ready(
                accountHandle = accounts.firstOrNull()?.handle
            )

            else -> PreparedCall.NeedsAccountSelection(accounts)
        }
    }

    @RequiresPermission(Manifest.permission.CALL_PHONE)
    override fun placeCall(
        number: String,
        accountHandle: PhoneAccountHandle?
    ) {
        val telecom = telecomManager ?: return
        val uri = Uri.fromParts("tel", number, null)

        val extras = Bundle().apply {
            if (accountHandle != null) {
                putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, accountHandle)
            }
        }

        telecom.placeCall(uri, extras)
    }

    private fun accountKey(handle: PhoneAccountHandle): String {
        val componentName = handle.componentName?.flattenToShortString().orEmpty()
        val id = handle.id.orEmpty()
        return "$componentName#$id"
    }
}