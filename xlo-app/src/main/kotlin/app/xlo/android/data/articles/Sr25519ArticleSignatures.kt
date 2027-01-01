package app.xlo.android.data.articles

import io.novasama.substrate_sdk_android.encrypt.SignatureVerifier
import io.novasama.substrate_sdk_android.encrypt.SignatureWrapper
import io.novasama.substrate_sdk_android.encrypt.Signer
import io.paritytech.polkadotapp.common.utils.logFailure
import javax.inject.Inject

class Sr25519ArticleSignatures @Inject constructor() : ArticleSignatures {
    override fun isValid(signature: ByteArray, message: ByteArray, publicKey: ByteArray): Boolean = runCatching {
        SignatureVerifier.verify(
            signatureWrapper = SignatureWrapper.Sr25519(signature),
            messageHashing = Signer.MessageHashing.SUBSTRATE,
            data = message,
            publicKey = publicKey,
        )
    }
        .logFailure("Failed to check the signature of an article")
        .getOrDefault(false)
}
