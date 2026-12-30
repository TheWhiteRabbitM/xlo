package app.xlo.android.presentation.links

import androidx.lifecycle.ViewModel
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.TextLink
import app.xlo.android.domain.possibleNames
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import javax.inject.Inject

@HiltViewModel
class PeopleLinksViewModel @Inject constructor(
    private val authorDirectory: AuthorDirectory,
) : ViewModel() {
    fun areNamesLoaded(): Boolean = authorDirectory.areNamesLoaded()

    fun accountOf(link: TextLink.Person): AccountId? = possibleNames(link.name).firstNotNullOfOrNull(authorDirectory::accountOf)
}
