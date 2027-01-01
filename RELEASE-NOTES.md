XLo 0.1.0-beta.3: a public test version.

Public posts on the Polkadot network. Anyone can read, and you sign in with SayLo to write. There is no server of ours. FOSS, under the GPL.

**New in beta.3**
- You can read without an account. Posts, profiles, photos and articles open without SayLo. To post, like or share you still sign in.
- Articles. In the menu there's a page with the articles people publish on the Polkadot network. XLo checks the signature and tells you when it can't verify who wrote one.
- Share an article in a post, send it to another app or copy its link. In a post from someone you follow, the link shows the title, the author and the first picture. Other apps get the title and the link, without the picture.
- Share a text or a link from another app to XLo, and it becomes the start of a post.
- If the network loses your posts, you still see them, marked as not online, with a button to publish them again.
- XLo warns you before the photos in your posts leave the network.
- Search finds a few more people, whose usernames were missing from the list.
- If the network isn't giving your account any room, XLo says so, instead of telling you that you've used it up. This one needs SayLo 0.1.0-beta.12.

**What you need.** To read, only XLo. To write, [SayLo 0.1.0-beta.10](https://github.com/TheWhiteRabbitM/saylo/releases) or newer on the same phone, with an account that has a username. I suggest the newest SayLo.

**Updating.** Install it over the version you have. Don't uninstall the old one first: your follows, bookmarks, drafts and the saved copy of your posts are only on the phone. XLo for PC 0.1.0 still works with it, so there's no new PC version.

**Good to know**
- Everything you post is public.
- Few people post for now, so expect a quiet place.
- Your latest 20 posts at most stay online. Photos last two to four weeks, and articles about two weeks unless somebody renews them.
- Nobody checks what articles say. A valid signature tells you which account wrote one, not that it's true.
- The first start can be slow. On a slow connection, everybody's posts can take a minute or more to appear.
- Alerts aren't instant: XLo checks about every 15 minutes on Wi-Fi and every hour on mobile data.

**What I tried.** On one phone, with test builds, I read articles and shared them in posts. The rest passed automatic tests only: reading without an account, posts marked as not online, the photo warning and the final way of sending an article to another app. This signed version hasn't been used on a phone yet, and neither has the update from beta.2. Nobody outside the project has audited the code.

**Which file?** `arm64-v8a` is for almost every phone. `armeabi-v7a` is for old ones, and I haven't tried it on one.

**Check your download.** Compare it with `SHA256SUMS.txt`. The signing certificate's SHA-256 is
`4b9be0320875a99c6bcc14ad10aa71de89dd32f46a6a556e2b17c5773d1c0a9f`

XLo is an independent project. It isn't made or endorsed by Parity or the Polkadot Community Foundation, and it has no connection with X Corp.
