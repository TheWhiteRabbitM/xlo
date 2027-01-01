package app.xlo.android.di

import app.xlo.android.data.articles.ArticleFiles
import app.xlo.android.data.articles.ArticleSignatures
import app.xlo.android.data.articles.BulletinFiles
import app.xlo.android.data.articles.BulletinIndex
import app.xlo.android.data.articles.FileIndex
import app.xlo.android.data.articles.Sr25519ArticleSignatures
import app.xlo.android.data.media.RealPhotoExpiryRepository
import app.xlo.android.domain.PhotoExpiryRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.tools_ipfs_api.Cid

@Module
@InstallIn(SingletonComponent::class)
interface ArticlesModule {
    @Binds
    fun bindFileIndex(impl: BulletinIndex): FileIndex

    @Binds
    fun bindArticleSignatures(impl: Sr25519ArticleSignatures): ArticleSignatures

    @Binds
    fun bindPhotoExpiryRepository(impl: RealPhotoExpiryRepository): PhotoExpiryRepository

    companion object {
        @Provides
        fun provideArticleFiles(bulletinFiles: BulletinFiles): ArticleFiles = ArticleFiles { bulletinFiles.read(Cid.decode(it.cid)) }
    }
}
