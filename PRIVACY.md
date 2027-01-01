# Privacy

*For XLo 0.1.0-beta.3. Last changed on 1 January 2027.*

XLo is for writing in public. It has no servers of ours, no ads and no statistics about you. This page says what becomes public, what doesn't, and what the computers of the network can notice.

## Reading without an account

You can read posts, profiles, photos and articles without SayLo and without a username. XLo then has no name or account to tell anybody. The computers of the network still see your internet address, as described below. Who you follow, your bookmarks and what you hide stay on the phone, and move to your account if you sign in.

## What is public

- Your posts, replies, quotes, photos and GIFs
- What you like and what you share
- Your profile: name, bio, photo and banner
- Your username and your account, which are on the Polkadot network anyway

It is signed with your account, so everybody can check that it comes from you. It isn't encrypted. Anybody can read it and keep a copy, also without XLo.

Your account is the same one you use in SayLo. Whoever knows your SayLo username can find your posts, and the other way round.

## What stays on your phone

Who you follow, your bookmarks, the posts you hid, the people you blocked, the posts you are still writing and your settings. If you use more than one account on the same phone, each has its own; your settings are shared. Signing out does not delete them: they are there when you sign in again. XLo has no backup: if you delete the app, they go with it. They are protected by the phone's own encryption.

XLo never receives your keys or your recovery phrase. SayLo keeps them, signs your posts and sends them.

## Deleting

If you delete a post, XLo publishes your feed again without it. It disappears for everybody who uses XLo, except from the bookmarks of people who saved it. We can't delete the copies that others made. Its photos can stay on the network for two to four weeks, and neither you nor we can remove them earlier.

XLo keeps a copy of your own posts on your phone. When it publishes and the network no longer has them, it asks you whether to put them back, because you may have deleted some from another phone. Until then they stay on your screens, marked as not online.

The network has room for a limited number of your posts. When a new one pushes older ones out, XLo tells you before you publish.

Before it sends photos, XLo makes them smaller and removes hidden data, such as the place where you took them.

## What the network can notice

XLo connects to public computers of the Polkadot network, run by independent operators. They see your internet address. A VPN hides it from them.

- XLo asks for the posts of everybody, not only of the people you follow, and it searches usernames on your phone. This way the operators don't learn whose posts and profiles you open. There are two exceptions. Until XLo has the list of usernames, usually only the first time you open it, it asks only for your posts and those of the people you follow. And if a person has no username, or the list can't be loaded, opening their page asks for that person alone.
- Before you publish, like or share, XLo asks for your own posts, so as not to lose any. The computer that answers can tell that your internet address goes with your account.
- When one of your posts with photos is more than 10 days old, XLo asks how long the network will keep those photos, to warn you before they disappear. The computer that answers can guess that they are yours.
- When your phone downloads a photo, the computer that has it can see which one. Photos from people you don't follow are downloaded only when you tap them. Photos from people you follow download by themselves, so those computers can guess whom you follow. To avoid it, turn on "Download photos only on tap" in the menu, under "What you see": then every photo from other people waits for your tap.
- XLo looks for articles only when you open the "Articles" page. It downloads all the files that could be an article and chooses on your phone, so the list does not say which one you read. An article that you open from a link is asked for by itself, and its pictures wait for your tap.
- An article linked in a post follows the rule of the photos. For the people you follow XLo downloads it, to show its title, its author and its first picture. For everybody else you see only the link until you open it.
- The list of usernames comes from one operator, and XLo asks a second one to confirm what changed. Both see your internet address. On the first start, and until the second one answers, you see the names from the first alone.
- If you turn on alerts, XLo connects every now and then while it is closed.

A link in a post or in an article opens in your browser; for an article, XLo shows you the address first. The site you visit sees you as any site does.

## SayLo

XLo asks SayLo for your username and your public account, and for the permission to publish. Each time you publish, it also hands your profile photo to SayLo, which uses it only if you choose so in its settings. You can disconnect XLo from SayLo at any time.

## XLo for PC

You can link XLo on a computer from the menu, under "Linked PCs". Nothing about it exists until you do.

- The computer and the phone talk directly over your local network, encrypted. There is no server in between. Others on the same network can notice that the two are talking, not what they say.
- The phone listens only while XLo is open, and only if you linked a computer or are showing a code.
- To link, you type on the computer a code shown on the phone. It works once and for five minutes.
- Your keys and your recovery phrase never reach the computer. The computer asks, and the phone publishes through SayLo.
- A linked computer receives your username, your account, the name of your phone model and the list of people you follow. While XLo is open on the phone, it can like, share and follow in your name. For each post, each deletion and each change to your profile, the phone asks you first.
- You can remove a computer at any time from the same screen.

## Google parts

XLo doesn't use Google's push notifications, and it has no Firebase service. It still contains two small closed source Google libraries, play-services-basement and play-services-tasks, inherited from the original app. None of XLo's screens use them.

## Permissions

XLo uses the network, and asks for the permission to show alerts only if you want them. It doesn't ask for the camera, the microphone, your contacts or your position. You pick photos with the phone's own picker, so XLo sees only those you choose.
