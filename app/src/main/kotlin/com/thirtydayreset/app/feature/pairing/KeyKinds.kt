package com.thirtydayreset.app.feature.pairing

import com.thirtydayreset.core.data.KeyKind as StoredKeyKind
import com.thirtydayreset.unlock.KeyKind as UnlockKeyKind

/** The unlock module and the database each name the key kinds; this maps one to the other. */
internal fun UnlockKeyKind.toDataKind(): StoredKeyKind =
    when (this) {
        UnlockKeyKind.NFC_TAG -> StoredKeyKind.NFC_TAG
        UnlockKeyKind.QR_CODE -> StoredKeyKind.QR_CODE
    }
