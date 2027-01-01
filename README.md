# XLo

Public posts on the Polkadot network, for Android 10 or later. Anyone can read. To post you sign in with [SayLo](https://github.com/TheWhiteRabbitM/saylo), and there is no server of ours in between.

> [!WARNING]
> Version 0.1.0-beta.3 is a test version. It has been used on very few phones and has not been audited. It uses the real Polkadot network, and everything you post is public.

XLo is an independent project, free and open source. It is a modified version of SayLo, which is a modified version of [polkadot-android-community](https://github.com/paritytech/polkadot-android-community), the open source code of the Polkadot app published by Parity. The XLo changes were made from December 2026 onwards. Parity, the Web3 Foundation and the Polkadot Community Foundation did not make, review or endorse it. It is not connected with X Corp.

## What it does

- Read posts, profiles and articles without an account
- Posts up to 1,024 characters, threads, replies, photos and GIFs
- Like, share and quote
- Articles that people publish on the Polkadot network: read them, share them in a post or send the link to another app. XLo says when it can't verify who wrote one
- Start a post from a text or a link that another app shares
- **For you**, with posts from people you don't follow. Your phone works out the order and usually says why a post is there. You can turn the tab off
- **Following**, newest first
- Search for people by username, and for words and hashtags in the posts online now
- A profile with name, bio, photo and banner
- Hide a post, block a person, delete your own posts
- Photos and banners from people you don't follow stay covered until you tap them. Profile pictures don't. You can make the photos of people you follow wait for a tap too
- Alerts for replies, mentions and quotes, if you turn them on
- Bookmarks and drafts, kept on your phone, separate for each account
- [XLo for PC](https://github.com/TheWhiteRabbitM/xlo-pc): read on a Windows computer, and post from it through your phone
- English, Italian, Spanish, French and German

## Before you install

- **Reading needs only XLo.** To post, like or share you need [SayLo 0.1.0-beta.10](https://github.com/TheWhiteRabbitM/saylo/releases) or newer, with an account that has a username. SayLo can't register new usernames yet: its page explains how to get one.
- **SayLo holds the keys.** XLo learns your username and your public account, and SayLo asks you before it lets XLo publish.
- **Posts are public.** Anyone can read and copy them, without XLo too.

## What to expect

- **It's quiet.** Few people post for now, and nothing is made up to fill the screen.
- **It isn't an archive.** Your latest posts stay online, 20 at most. Older ones drop out. Your posts share a small space with your SayLo messages, and new messages can push them off the network until you publish again. When that happens XLo still shows them to you, marked as not online, with a button to publish them again.
- **Photos last two to four weeks** on the network. XLo warns you when yours are about to go.
- **The first start can be slow.** XLo loads the list of usernames before it shows everybody's posts. On a slow connection that can take a minute or more.
- **Counts are what your phone can see now**, not totals. There are no follower numbers and no views, because the network doesn't have them.
- **Alerts can be late.** No server can wake your phone, so XLo checks about every 15 minutes on Wi-Fi and every hour on mobile data. Android can delay that.
- **Reading everybody costs data.** Each time it connects, XLo sends about 270 KB to ask for everybody's posts.
- **Hiding and blocking work on your phone only.** A person you block isn't told and can still read your posts. Nobody moderates the network.
- **A username doesn't prove that there is a person behind it.** It takes a device check or a payment, so making many accounts is harder, not impossible.
- No video, and no private messages: those are in SayLo.

What others can see about you is in [PRIVACY.md](./PRIVACY.md). The [website](https://thewhiterabbitm.github.io/saylo/xlo/) shows how it works.

## Build it yourself

You need JDK 21, the Android SDK (platform 36), NDK 29.0.14206865, Rust with `cargo-ndk` and Python 3. Linux is what we build on.

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android i686-linux-android
cargo install cargo-ndk

cp local.properties.example local.properties              # then set the SDK and NDK paths
cp app/google-services.example.json app/google-services.json
keytool -genkeypair -keystore develop_key.jks -alias dev -keyalg RSA -keysize 2048 -validity 10000
# put the password you chose in CI_KEYSTORE_PASS and CI_KEYSTORE_KEY_PASS, and "dev" in CI_KEYSTORE_KEY_ALIAS

./gradlew :xlo-app:assembleDebug
```

XLo is the `xlo-app` module. The `app` module is SayLo, inherited with the code: don't install it from here. The Google file is a placeholder for that module, and XLo doesn't use it. Test and signed versions of XLo share the same public posts: what you publish from a test build is seen by everyone.

For the signed version, set `XLO_RELEASE_KEYSTORE_FILE` and `XLO_RELEASE_KEYSTORE_PASS` in `local.properties` (the key's alias is `xlo`) and run `./gradlew :xlo-app:assembleRelease -Pxlo.splitAbi=true`.

## Licence

[GNU General Public License v3.0](./LICENSE), like the original. The original code belongs to its authors. The database library is SQLCipher, copyright Zetetic LLC, under its [BSD-style licence](https://www.zetetic.net/sqlcipher/license/). Polkadot and X are trademarks of their owners.
