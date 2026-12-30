package app.xlo.android.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.domain.TextLink
import app.xlo.android.domain.WritePostTarget
import app.xlo.android.presentation.alerts.AlertsViewModel
import app.xlo.android.presentation.bookmarks.BookmarksViewModel
import app.xlo.android.presentation.bookmarks.compose.BookmarksScreen
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.compose.AskSayLoEffect
import app.xlo.android.presentation.common.compose.MediaViewer
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.SaveFailuresEffect
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.showToast
import app.xlo.android.presentation.content.ContentViewModel
import app.xlo.android.presentation.content.compose.ContentScreen
import app.xlo.android.presentation.content.compose.PostMenuSheet
import app.xlo.android.presentation.deletePost.DeletePostViewModel
import app.xlo.android.presentation.editProfile.EditProfileViewModel
import app.xlo.android.presentation.editProfile.compose.EditProfileScreen
import app.xlo.android.presentation.home.ForYouViewModel
import app.xlo.android.presentation.home.HomeViewModel
import app.xlo.android.presentation.home.compose.HomeDrawer
import app.xlo.android.presentation.home.compose.HomeScreen
import app.xlo.android.presentation.language.LanguageScreen
import app.xlo.android.presentation.linkedPcs.LinkedPcsViewModel
import app.xlo.android.presentation.linkedPcs.PcRequestsViewModel
import app.xlo.android.presentation.linkedPcs.compose.LinkedPcsScreen
import app.xlo.android.presentation.linkedPcs.compose.PcRequestsEffect
import app.xlo.android.presentation.links.PeopleLinksViewModel
import app.xlo.android.presentation.messages.compose.MessagesScreen
import app.xlo.android.presentation.notifications.NotificationsViewModel
import app.xlo.android.presentation.notifications.compose.NotificationsScreen
import app.xlo.android.presentation.postDetail.PostDetailViewModel
import app.xlo.android.presentation.postDetail.compose.PostDetailScreen
import app.xlo.android.presentation.profile.ProfileViewModel
import app.xlo.android.presentation.profile.compose.ProfileScreen
import app.xlo.android.presentation.reactions.ReactionsViewModel
import app.xlo.android.presentation.reactions.ShareSheet
import app.xlo.android.presentation.saylo.SayLoContract
import app.xlo.android.presentation.saylo.SayLoViewModel
import app.xlo.android.presentation.saylo.compose.SayLoScreen
import app.xlo.android.presentation.search.SearchViewModel
import app.xlo.android.presentation.search.compose.SearchScreen
import app.xlo.android.presentation.sendPost.SendPostViewModel
import app.xlo.android.presentation.sendPost.toChooserIntent
import app.xlo.android.presentation.writePost.WritePostViewModel
import app.xlo.android.presentation.writePost.compose.WritePostScreen
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.common.utils.browseUrl
import io.paritytech.polkadotapp.design.components.dialog.NovaAlertDialog
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.design.utils.collectAsEffect
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import io.paritytech.polkadotapp.common.R as RCommon

private const val WRITE_ROUTE = "write"
private const val BOOKMARKS_ROUTE = "bookmarks"
private const val SAYLO_ROUTE = "saylo"
private const val EDIT_PROFILE_ROUTE = "editProfile"
private const val LANGUAGE_ROUTE = "language"
private const val CONTENT_ROUTE = "content"
private const val PCS_ROUTE = "pcs"
private const val REPLY_PREFIX = "reply:"
private const val QUOTE_PREFIX = "quote:"
private const val POST_PREFIX = "post:"
private const val PROFILE_PREFIX = "profile:"

private val ROUTES_WITHOUT_WRITING = setOf(SAYLO_ROUTE, LANGUAGE_ROUTE, CONTENT_ROUTE, PCS_ROUTE)

private class OpenedMedia(val media: ImmutableList<PostMedia>, val index: Int)

@Composable
fun XloNavHost(isNotificationsAsked: Boolean, onNotificationsOpened: () -> Unit) {
    val sayLo = hiltViewModel<SayLoViewModel>()
    val state by sayLo.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { sayLo.onAppStarted() }

    val account = state.account?.accountId

    if (account == null) {
        SayLoScreen(sayLo, onBack = null)
    } else {
        // Another account starts from its own first screen.
        key(account) { SignedInNavHost(sayLo, account, isNotificationsAsked, onNotificationsOpened) }
    }
}

@Composable
private fun SignedInNavHost(sayLo: SayLoContract, account: AccountId, isNotificationsAsked: Boolean, onNotificationsOpened: () -> Unit) {
    var stack by rememberSaveable { mutableStateOf(arrayListOf(XloTab.Home.name)) }
    var openedMedia by remember { mutableStateOf<OpenedMedia?>(null) }
    val savedScreens = rememberSaveableStateHolder()

    val open = { route: String -> if (stack.last() != route) stack = ArrayList(stack + route) }
    val back = { if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) }
    val selectTab = { tab: XloTab -> stack = if (tab == XloTab.Home) arrayListOf(tab.name) else arrayListOf(XloTab.Home.name, tab.name) }
    var menuOf by remember { mutableStateOf<PostUiModel?>(null) }
    var sharing by remember { mutableStateOf<PostUiModel?>(null) }
    val bookmarks = hiltViewModel<BookmarksViewModel>()
    val reactions = hiltViewModel<ReactionsViewModel>()
    val sendPost = hiltViewModel<SendPostViewModel>()
    val deletePost = hiltViewModel<DeletePostViewModel>()
    val people = hiltViewModel<PeopleLinksViewModel>()
    var deleting by remember { mutableStateOf<PostUiModel?>(null) }
    var tagToSearch by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val callbacks = remember(stack, bookmarks, reactions, sendPost, people, context) {
        PostCallbacks(
            onOpen = { open(POST_PREFIX + it.toRoute()) },
            onAuthorClick = { open(PROFILE_PREFIX + it) },
            onReply = { open(REPLY_PREFIX + it.ref.toRoute()) },
            onShare = { sharing = it },
            onLike = reactions::onLikeToggled,
            onBookmark = bookmarks::onBookmarkToggled,
            onSend = sendPost::onSendClicked,
            onMenu = { menuOf = it },
            onMediaClick = { media, index -> openedMedia = OpenedMedia(media, index) },
            onLinkClick = { link ->
                when (link) {
                    is TextLink.Web -> context.browseUrl(link.url)
                    is TextLink.Person -> {
                        val person = people.accountOf(link)
                        when {
                            person != null -> open(PROFILE_PREFIX + person)
                            people.areNamesLoaded() -> context.showToast(RCommon.string.xlo_person_not_found)
                            else -> context.showToast(RCommon.string.xlo_names_loading)
                        }
                    }
                    is TextLink.Tag -> {
                        tagToSearch = link.tag
                        open(XloTab.Search.name)
                    }
                }
            },
        )
    }

    BackHandler(enabled = stack.size > 1, onBack = back)
    LaunchedEffect(isNotificationsAsked) {
        if (isNotificationsAsked) {
            selectTab(XloTab.Notifications)
            onNotificationsOpened()
        }
    }

    val route = stack.last()
    val tab = XloTab.entries.firstOrNull { it.name == route }

    val home = hiltViewModel<HomeViewModel>()
    val forYou = hiltViewModel<ForYouViewModel>()
    val content = hiltViewModel<ContentViewModel>()
    val notifications = hiltViewModel<NotificationsViewModel>()
    val alerts = hiltViewModel<AlertsViewModel>()
    val unseenNotifications by notifications.unseenCount.collectAsStateWithLifecycle()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    HomeDrawer(
        contract = home,
        drawer = drawer,
        gesturesEnabled = tab == XloTab.Home,
        onOpenProfile = { open(PROFILE_PREFIX + account) },
        onOpenBookmarks = { open(BOOKMARKS_ROUTE) },
        onOpenContent = { open(CONTENT_ROUTE) },
        onOpenLanguage = { open(LANGUAGE_ROUTE) },
        onOpenPcs = { open(PCS_ROUTE) },
        onOpenSayLo = { open(SAYLO_ROUTE) },
    ) {
        savedScreens.SaveableStateProvider(route) {
            if (route == WRITE_ROUTE || route.startsWith(REPLY_PREFIX) || route.startsWith(QUOTE_PREFIX)) {
                WritePostScreen(contract = writePostViewModel(route, account), onClose = back)
            } else if (route == EDIT_PROFILE_ROUTE) {
                EditProfileScreen(hiltViewModel<EditProfileViewModel>(key = "$route:$account"), onClose = back)
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        when (tab) {
                            XloTab.Home -> HomeScreen(home, forYou, callbacks, onOpenMenu = { scope.launch { drawer.open() } })
                            XloTab.Search -> hiltViewModel<SearchViewModel>().let { search ->
                                LaunchedEffect(tagToSearch) {
                                    tagToSearch?.let(search::onQueryChanged)
                                    tagToSearch = null
                                }
                                SearchScreen(search, callbacks)
                            }
                            XloTab.Notifications -> NotificationsScreen(notifications, alerts, callbacks)
                            XloTab.Messages -> MessagesScreen(sayLo::onOpenSayLoClicked)
                            null -> when {
                                route == BOOKMARKS_ROUTE -> BookmarksScreen(bookmarks, callbacks, onBack = back)

                                route == SAYLO_ROUTE -> SayLoScreen(sayLo, onBack = back)

                                route == LANGUAGE_ROUTE -> LanguageScreen(onBack = back)

                                route == PCS_ROUTE -> LinkedPcsScreen(hiltViewModel<LinkedPcsViewModel>(), onBack = back)

                                route == CONTENT_ROUTE -> ContentScreen(content, alerts, onBack = back)

                                route.startsWith(POST_PREFIX) ->
                                    postDetailViewModel(route).let { PostDetailScreen(it, callbacks, onBack = back) }

                                else -> profileViewModel(route).let { ProfileScreen(it, callbacks, onEdit = { open(EDIT_PROFILE_ROUTE) }, onBack = back) }
                            }
                        }
                        if (!route.startsWith(POST_PREFIX) && route !in ROUTES_WITHOUT_WRITING) {
                            WriteButton(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(PolkadotTheme.spacings.mediumIncreased),
                                onClick = { open(WRITE_ROUTE) },
                            )
                        }
                    }
                    XloBottomBar(selected = tab, unseenNotifications = unseenNotifications, onSelect = {
                        if (it == XloTab.Home && tab == XloTab.Home) forYou.onRefresh()
                        selectTab(it)
                    })
                }
            }
        }
    }

    SaveFailuresEffect(bookmarks.saveFailures)
    SaveFailuresEffect(content.saveFailures)
    MessagesEffect(content.messages)
    MessagesEffect(sayLo.openFailures)
    ReactionEffects(reactions)
    SendPostEffect(sendPost)
    DeletePostEffect(deletePost)
    PcRequestsEffect(hiltViewModel<PcRequestsViewModel>())
    sharing?.let { post ->
        ShareSheet(
            post = post,
            onShareToggle = reactions::onShareToggled,
            onQuote = { open(QUOTE_PREFIX + it.ref.toRoute()) },
            onDismiss = { sharing = null },
        )
    }
    menuOf?.let { post ->
        // What was hidden from its own page must not stay open.
        val leave = { if (route == POST_PREFIX + post.ref.toRoute()) back() }
        PostMenuSheet(
            post = post,
            onDelete = { deleting = it },
            onHide = {
                content.onPostHidden(it.ref)
                leave()
            },
            onBlock = {
                content.onAuthorBlocked(it.author.account)
                leave()
            },
            onDismiss = { menuOf = null },
        )
    }
    deleting?.let { post ->
        val close = { deleting = null }
        NovaAlertDialog(
            title = stringResource(RCommon.string.xlo_delete_title),
            text = stringResource(RCommon.string.xlo_delete_text),
            positiveButtonTitle = stringResource(RCommon.string.xlo_delete_action),
            onPositiveButtonClick = {
                close()
                deletePost.onDeleteConfirmed(post)
                if (route == POST_PREFIX + post.ref.toRoute()) back()
            },
            negativeButtonTitle = stringResource(RCommon.string.common_cancel),
            onNegativeButtonClick = close,
            onDismissRequest = close,
        )
    }
    openedMedia?.let { opened -> MediaViewer(opened.media, opened.index, onClose = { openedMedia = null }) }
}

@Composable
private fun MessagesEffect(messages: Flow<Int>) {
    val context = LocalContext.current
    messages.collectAsEffect { _, message -> context.showToast(message) }
}

@Composable
private fun ReactionEffects(reactions: ReactionsViewModel) {
    val context = LocalContext.current
    AskSayLoEffect(reactions.publishing)
    reactions.failures.collectAsEffect { _, _ -> context.showToast(RCommon.string.xlo_reaction_error) }
}

@Composable
private fun DeletePostEffect(deletePost: DeletePostViewModel) {
    AskSayLoEffect(deletePost.publishing)
    MessagesEffect(deletePost.messages)
}

@Composable
private fun SendPostEffect(sendPost: SendPostViewModel) {
    val context = LocalContext.current
    sendPost.posts.collectAsEffect { _, toSend ->
        if (toSend.hasMissingImages) context.showToast(RCommon.string.xlo_send_without_photos)
        context.startActivity(toSend.toChooserIntent(context))
    }
}

@Composable
private fun WriteButton(modifier: Modifier, onClick: () -> Unit) {
    FloatingActionButton(
        modifier = modifier,
        onClick = onClick,
        shape = PolkadotTheme.shapes.full,
        containerColor = PolkadotTheme.colors.bg.accent,
        contentColor = PolkadotTheme.colors.fg.staticWhite,
    ) {
        NovaIcon(
            modifier = Modifier.size(26.dp),
            imageVector = XloIcons.Plus,
            contentDescription = stringResource(RCommon.string.xlo_write_action),
        )
    }
}

@Composable
private fun writePostViewModel(route: String, account: AccountId): WritePostViewModel {
    return hiltViewModel<WritePostViewModel, WritePostViewModel.Factory>(key = "$route:$account") { factory ->
        factory.create(
            account,
            WritePostTarget(
                replyTo = route.takeIf { it.startsWith(REPLY_PREFIX) }?.removePrefix(REPLY_PREFIX)?.toPostRef(),
                quote = route.takeIf { it.startsWith(QUOTE_PREFIX) }?.removePrefix(QUOTE_PREFIX)?.toPostRef(),
            )
        )
    }
}

@Composable
private fun postDetailViewModel(route: String): PostDetailViewModel {
    return hiltViewModel<PostDetailViewModel, PostDetailViewModel.Factory>(key = route) { factory ->
        factory.create(route.removePrefix(POST_PREFIX).toPostRef())
    }
}

@Composable
private fun profileViewModel(route: String): ProfileViewModel {
    return hiltViewModel<ProfileViewModel, ProfileViewModel.Factory>(key = route) { factory ->
        factory.create(route.removePrefix(PROFILE_PREFIX).hexToDataByteArray())
    }
}

private fun PostRef.toRoute() = "$author:${id.value}"

private fun String.toPostRef() = PostRef(substringBefore(':').hexToDataByteArray(), PublicPostId(substringAfter(':')))
