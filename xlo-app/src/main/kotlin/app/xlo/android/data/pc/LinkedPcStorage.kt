package app.xlo.android.data.pc

import app.xlo.android.domain.pc.LinkedPc
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

private const val KEY = "XloLinkedPcs"

class KeptPc(val pc: LinkedPc, val key: ByteArray)

@Serializable
private class SavedPc(val id: String, val name: String, val account: String, val key: String)

/** The computers that every account used on this phone linked, each with the key to recognise it. */
@Singleton
class LinkedPcStorage @Inject constructor(private val preferences: Preferences) {
    private val kept = MutableStateFlow(load())

    val pcs: StateFlow<List<KeptPc>> = kept

    @Synchronized
    fun add(pc: KeptPc) = save(kept.value.filterNot { it.pc.id == pc.pc.id } + pc)

    @Synchronized
    fun remove(id: String) = save(kept.value.filterNot { it.pc.id == id })

    private fun save(pcs: List<KeptPc>) {
        val saved = pcs.map { SavedPc(it.pc.id, it.pc.name, it.pc.account.toString(), Base64.getEncoder().encodeToString(it.key)) }
        preferences.putString(KEY, Json.encodeToString(saved))
        kept.value = pcs
    }

    private fun load(): List<KeptPc> = runCatching {
        Json.decodeFromString<List<SavedPc>>(preferences.getString(KEY) ?: "[]")
            .map { KeptPc(LinkedPc(it.id, it.name, it.account.hexToDataByteArray()), Base64.getDecoder().decode(it.key)) }
    }.getOrDefault(emptyList())
}
