package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId

/** Lets the user decide about their old posts before their feed changes. */
interface FeedQuestions {
    /** With a yes the change that raised [question] goes through at the next attempt. A no to [FeedQuestion.Lost] leaves those posts out for good. */
    fun answer(question: FeedQuestion, isYes: Boolean): Result<Unit>
}

sealed interface FeedQuestion {
    val posts: Int

    /** The network no longer has these posts, and the user may have deleted some from another phone: should they come back? */
    data class Lost(val author: AccountId, override val posts: Int) : FeedQuestion

    /** These old posts have to go to make room for a change that is not a post: should it be made? */
    data class Leaving(val author: AccountId, override val posts: Int) : FeedQuestion
}

class FeedQuestionException(val question: FeedQuestion) : Exception("The user has to decide first: $question")
