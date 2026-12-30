package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedTopics
import io.paritytech.polkadotapp.feature_statement_store_api.data.Statement
import io.paritytech.polkadotapp.feature_statement_store_api.domain.StatementStoreMessageProver
import javax.inject.Inject

class FeedStatementVerifier @Inject constructor(
    private val prover: StatementStoreMessageProver,
    private val feedTopics: FeedTopics,
) {
    // Anyone can write under a public topic and a node can return anything, so neither is trusted here. A signature that
    // cannot even be read must not stop the feeds of the others.
    suspend fun authorOf(statement: Statement): AccountId? {
        val signer = statement.proof.publicKey.toDataByteArray()
        val isOwnFeed = statement.body.topic1.contentEquals(feedTopics.feedTopic(signer))

        return signer.takeIf { isOwnFeed && hasValidProof(statement) }
    }

    private suspend fun hasValidProof(statement: Statement): Boolean =
        runCancellableCatching { prover.verifyMessageProof(statement.body, statement.proof) }
            .logFailure("Failed to check the signature of a feed")
            .getOrDefault(false)
}
