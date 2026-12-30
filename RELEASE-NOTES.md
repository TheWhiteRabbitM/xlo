XLo 0.1.0-beta.2: a public test version.

Public posts on the Polkadot network. You sign in with SayLo, and there is no server of ours. FOSS, under the GPL.

**New in beta.2**
- XLo for PC. A Windows app to read XLo on the computer, and to post from it through your phone. Link it from the menu, Linked PCs. Your keys never leave the phone, and the phone asks you before every post, deletion or profile change. [Get it here](https://github.com/TheWhiteRabbitM/xlo-pc/releases).
- What you're writing is saved. If Android closes XLo, you find it again.
- If you use more than one account, each has its own follows, bookmarks, blocks and drafts.
- XLo tells you before a new post pushes your oldest ones off the network. If the network has lost your posts, it asks before putting them back.
- You can make every photo wait for a tap, also from people you follow. It's in the menu, under What you see.
- You can paste a text that is too long and cut it down. The circle under it stays red until it fits.
- If the list of usernames can't be loaded, search shows what it has and says something may be missing.
- Better labels for screen readers.
- Security fixes, so please update.

**You need [SayLo 0.1.0-beta.10](https://github.com/TheWhiteRabbitM/saylo/releases) or newer**, on the same phone, with an account that has a username. Nothing in this version needs a newer one.

**Updating.** Install it over beta.1. Sign in with the account you were using before you switch to another: the first account that signs in keeps your old follows, bookmarks and blocks.

**Good to know**
- Everything you post is public.
- Few people post for now, so expect a quiet place.
- Your latest 20 posts at most stay online, and photos last about two weeks.
- Alerts aren't instant: XLo checks about every 15 minutes on Wi-Fi and every hour on mobile data.
- To post from the computer, XLo has to stay open on the phone, on the same Wi-Fi.

I tried a test build of the same code on one phone, linked to one Windows PC, and it worked. The rest passed automatic tests. This signed version hasn't been used on a phone yet, and neither has the update from beta.1. Nobody outside the project has audited the code.

**Which file?** `arm64-v8a` is for almost every phone. `armeabi-v7a` is for old ones, and I haven't tried it on one.

**Check your download.** Compare it with `SHA256SUMS.txt`. The signing certificate's SHA-256 is
`4b9be0320875a99c6bcc14ad10aa71de89dd32f46a6a556e2b17c5773d1c0a9f`

XLo is an independent project. It isn't made or endorsed by Parity or the Polkadot Community Foundation, and it has no connection with X Corp.
