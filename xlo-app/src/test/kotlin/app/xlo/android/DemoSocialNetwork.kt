package app.xlo.android

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.net.toUri
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.AuthorProfile
import app.xlo.android.domain.authorProfile
import app.xlo.android.domain.saylo.SayLoAccountRepository
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.feature_posts_api.domain.BookmarkRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestion
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestionException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestions
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.OwnMediaRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.PostPublisher
import io.paritytech.polkadotapp.feature_posts_api.domain.ProfileRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.ReactionRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.SavedPosts
import io.paritytech.polkadotapp.feature_posts_api.domain.SavedPostsRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.TimelineRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReaction
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.ProfileChanges
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

const val DEMO_USERNAME = "tu"

private const val MINUTE = 60L
private const val HOUR = 60 * MINUTE
private const val LAKE = "lake"
private const val NIGHT = "night"

private val ENGLISH = mapOf(
    "Buongiorno! Primo post di prova su XLo ☀️" to "Good morning! First test post on XLo ☀️",
    "Ieri dal lago, prima e dopo il tramonto." to "Yesterday at the lake, before and after sunset.",
    "Nella scheda Seguiti vedi solo chi segui, dal più recente al più vecchio." to "The Following tab shows only the people you follow, newest first.",
    "Ogni autore tiene pubblicati solo i suoi ultimi post, non un archivio completo." to "Each author keeps only their latest posts online, not a full archive.",
    "Se mi segui, questo post compare nella tua timeline." to "Follow me and this post shows up in your timeline.",
    "Un saluto a @tu, che oggi prova XLo." to "Hello to @tu, who is trying XLo today.",
)

/** A made-up network in memory. It exists only in the tests. */
@Singleton
class DemoSocialNetwork @Inject constructor(
    private val currentTimeContext: CurrentTimeContext,
    private val sayLoAccounts: SayLoAccountRepository,
) : PostPublisher, ProfileRepository, TimelineRepository, ReactionRepository, FollowRepository, BookmarkRepository, AuthorDirectory, FeedQuestions, OwnMediaRepository, SavedPostsRepository {
    /** What the next publication asks the user first. */
    var nextQuestion: FeedQuestion? = null
    val answers = mutableListOf<Boolean>()
    var leavingPosts = 0
    var cannotSave = false
    val areNamesHere = MutableStateFlow(true)
    var nameRetries = 0

    var nextFailure: FeedPublishFailure? = null
    var failuresLeft = 1

    /** Whose posts the node was asked for, one set per question. */
    val asked = mutableListOf<Set<AccountId>>()

    private val names = listOf("Ada", "Bruno", "Chiara", "Dario").associateBy(::demoAccount)

    override val me: StateFlow<AccountId?> = sayLoAccounts.accountId

    override val profiles = MutableStateFlow(emptyMap<AccountId, PublicProfile>())

    private val follows = MutableStateFlow(setOf(demoAccount("Ada"), demoAccount("Bruno")))
    private val saved = MutableStateFlow(SavedPosts.NONE)
    private val bookmarked = MutableStateFlow(emptyList<PublicPost>())

    private val adaHello = demoPost("Ada", 4 * MINUTE, "Buongiorno! Primo post di prova su XLo ☀️")
    private val myPost = demoPost("Tu", 3 * HOUR, "Sto provando XLo.")
    private val lakePost = demoPost("Chiara", 90 * MINUTE, "Ieri dal lago, prima e dopo il tramonto.", LAKE, NIGHT)
    private val reactions = MutableStateFlow(
        listOf(
            PostReaction(PostReactionKind.Share, demoAccount("Bruno"), lakePost.ref, nowSeconds() - 30 * MINUTE),
            PostReaction(PostReactionKind.Like, demoAccount("Bruno"), adaHello.ref, nowSeconds() - MINUTE),
            PostReaction(PostReactionKind.Like, demoAccount("Chiara"), adaHello.ref, nowSeconds() - 2 * MINUTE),
            PostReaction(PostReactionKind.Like, demoAccount("Chiara"), myPost.ref, nowSeconds() - 50 * MINUTE),
            PostReaction(PostReactionKind.Share, demoAccount("Dario"), myPost.ref, nowSeconds() - 55 * MINUTE),
        )
    )

    private val posts = MutableStateFlow(
        listOf(
            adaHello,
            demoReply("Bruno", 3 * MINUTE, "Buongiorno Ada! Qui si comincia bene.", adaHello),
            demoReply("Dario", 2 * MINUTE, "Funziona 👍", adaHello),
            demoPost("Chiara", 20 * MINUTE, "Se mi segui, questo post compare nella tua timeline."),
            demoPost("Bruno", 47 * MINUTE, "Nella scheda Seguiti vedi solo chi segui, dal più recente al più vecchio."),
            lakePost,
            demoPost("Dario", 2 * HOUR, "Ogni autore tiene pubblicati solo i suoi ultimi post, non un archivio completo."),
            demoReply("Ada", 2 * HOUR + 10 * MINUTE, "Che bello averti qui! Come ti trovi?", myPost),
            demoPost("Bruno", 2 * HOUR + 30 * MINUTE, "Un saluto a @tu, che oggi prova XLo."),
            myPost,
            demoPost(
                "Ada",
                5 * HOUR,
                "Un post più lungo, per vedere come va a capo il testo. I post sono pubblici e non cifrati: " +
                    "chiunque conosca l'account può leggerli, quindi meglio non scrivere niente di privato."
            ),
        )
    )

    override fun profileOf(account: AccountId): AuthorProfile? {
        val username = sayLoAccounts.account.value?.takeIf { it.accountId == account }?.username ?: names[account]

        return username?.let { authorProfile(it, "@${it.lowercase()}", profiles.value[account]) }
    }

    override fun accountOf(username: String): AccountId? {
        val signedIn = sayLoAccounts.account.value?.takeIf { it.username.equals(username, ignoreCase = true) }

        return signedIn?.accountId ?: names.entries.firstOrNull { areNamesHere.value && it.value.equals(username, ignoreCase = true) }?.key
    }

    override fun profileChanges(): Flow<Unit> = combine(sayLoAccounts.account, profiles) { _, _ -> }

    override fun search(term: String): Flow<Result<List<AccountId>>> = areNamesHere.map { areHere ->
        if (areHere) {
            Result.success(names.filter { term.isNotBlank() && it.value.contains(term.trim(), ignoreCase = true) }.keys.toList())
        } else {
            Result.failure(IllegalStateException("No names yet"))
        }
    }

    override fun everybody(): Flow<Set<AccountId>> = areNamesHere.map { if (it) names.keys else emptySet() }

    override fun areNamesLoaded(): Boolean = areNamesHere.value

    override fun retryNames() {
        nameRetries++
    }

    override fun followed(): Flow<Set<AccountId>> = follows

    override suspend fun follow(account: AccountId): Result<Unit> = unlessFull { follows.update { it + account } }

    override suspend fun unfollow(account: AccountId): Result<Unit> = unlessFull { follows.update { it - account } }

    override fun bookmarks(): Flow<List<PublicPost>> = bookmarked

    override suspend fun toggle(post: PublicPost): Result<Unit> = Result.success(
        bookmarked.update { all -> all.filter { it.ref != post.ref }.let { if (it.size == all.size) all + post else it } }
    )

    override fun feedsOf(authors: Set<AccountId>): Flow<Result<PublicFeeds>> = combine(posts.onStart { asked += authors }, reactions) { posts, reactions ->
        Result.success(
            PublicFeeds(
                posts = posts.filter { it.author in authors }.sortedByDescending { it.createdAtSeconds },
                reactions = reactions.filter { it.author in authors }.sortedByDescending { it.createdAtSeconds },
            )
        )
    }

    override fun own(): Flow<List<PostReaction>> = combine(reactions, me) { all, me -> all.filter { it.author == me } }

    override suspend fun set(kind: PostReactionKind, post: PostRef, isOn: Boolean): Result<Unit> = unlessFailing {
        val me = requireNotNull(me.value)
        reactions.update { all ->
            all.filterNot { it.kind == kind && it.author == me && it.post == post } + listOfNotNull(PostReaction(kind, me, post, nowSeconds()).takeIf { isOn })
        }
    }

    override suspend fun publish(thread: List<PostDraft>): Result<List<PublicPostId>> = unlessFailing {
        thread.fold(emptyList<PublicPost>()) { published, draft ->
            val replyTo = published.lastOrNull()?.ref ?: draft.replyTo
            published + PublicPost(newId(), requireNotNull(me.value), draft.text, nowSeconds() + published.size, replyTo, draft.quote, draft.media)
        }
            .also { published -> posts.update { it + published } }
            .map { it.id }
    }

    override suspend fun delete(post: PostRef): Result<Unit> = unlessFailing { posts.update { all -> all.filterNot { it.ref == post } } }

    override suspend fun postsLeavingWith(thread: List<PostDraft>): Int = if (thread.isEmpty()) 0 else leavingPosts

    override fun answer(question: FeedQuestion, isYes: Boolean): Result<Unit> {
        answers += isYes
        nextQuestion = null
        return Result.success(Unit)
    }

    override fun savedPosts(): Flow<SavedPosts> = saved

    override suspend fun publishAgain(): Result<Unit> = unlessFailing {
        posts.update { it + saved.value.posts }
        saved.value = SavedPosts.NONE
    }

    /** As if the network had dropped what the user published. */
    fun loseOwnPosts() {
        val (own, others) = posts.value.partition { it.author == me.value }
        posts.value = others
        saved.value = SavedPosts(own, areArriving = false)
    }

    override fun mediaOf(account: AccountId): Set<DataByteArray> = emptySet()

    override suspend fun save(changes: ProfileChanges): Result<Unit> = unlessFailing {
        val account = requireNotNull(me.value)
        profiles.update { it + (account to changes.appliedTo(it[account] ?: PublicProfile.EMPTY)) }
    }

    private fun unlessFull(action: () -> Unit): Result<Unit> = if (cannotSave) Result.failure(IllegalStateException("The phone is full")) else Result.success(action())

    private fun <T> unlessFailing(action: () -> T): Result<T> {
        nextQuestion?.let { return Result.failure(FeedQuestionException(it)) }
        val failure = nextFailure ?: return Result.success(action())
        failuresLeft--
        if (failuresLeft <= 0) nextFailure = null

        return Result.failure(FeedPublishException(failure))
    }

    /** For the pictures shown to people who do not read Italian. */
    fun showEnglishPosts() = posts.update { all ->
        all.map { post -> PublicPost(post.id, post.author, ENGLISH[post.text] ?: post.text, post.createdAtSeconds, post.replyTo, post.quote, post.media) }
    }

    fun addPost(author: String, text: String, vararg media: PostMedia): PostRef {
        val post = PublicPost(newId(), demoAccount(author), text, nowSeconds(), replyTo = null, quote = null, media.toList())
        posts.update { listOf(post) + it }

        return post.ref
    }

    fun addOldPost(author: String, text: String, daysAgo: Int, vararg media: PostMedia) = posts.update {
        it + PublicPost(newId(), demoAccount(author), text, nowSeconds() - daysAgo * 24 * HOUR, replyTo = null, quote = null, media.toList())
    }

    fun addShare(author: String, post: PostRef) = reactions.update { it + PostReaction(PostReactionKind.Share, demoAccount(author), post, nowSeconds()) }

    fun setName(username: String, name: String) = profiles.update {
        it + (demoAccount(username) to PublicProfile(name, bio = "", avatar = null, cover = 0, coverPhoto = null))
    }

    private fun demoPost(author: String, secondsAgo: Long, text: String, vararg photos: String): PublicPost {
        val media = photos.map { PostMedia(PostMediaType.Image, demoPhoto(it), width = 320, height = 180) }

        return PublicPost(newId(), demoAccount(author), text, nowSeconds() - secondsAgo, replyTo = null, quote = null, media)
    }

    private fun demoReply(author: String, secondsAgo: Long, text: String, parent: PublicPost): PublicPost {
        return PublicPost(newId(), demoAccount(author), text, nowSeconds() - secondsAgo, parent.ref, quote = null, media = emptyList())
    }

    private fun nowSeconds() = currentTimeContext.currentTime().epochSeconds

    private fun newId() = PublicPostId(UUID.randomUUID().toString().toByteArray().blake2b256().toDataByteArray().toString())
}

fun demoAccount(name: String): AccountId = "xlo:demo:$name".toByteArray().blake2b256().toDataByteArray()

fun demoPhoto(name: String): String {
    val file = File(System.getProperty("java.io.tmpdir"), "xlo-$name.png")
    val bitmap = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply { eraseColor(if (name == LAKE) Color.rgb(230, 140, 90) else Color.rgb(40, 60, 120)) }
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    return file.toUri().toString()
}
