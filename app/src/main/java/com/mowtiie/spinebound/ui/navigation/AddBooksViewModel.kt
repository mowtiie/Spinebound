package com.mowtiie.spinebound.ui.navigation

import androidx.lifecycle.ViewModel
import com.mowtiie.spinebound.data.repository.ImportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

// Adding books from the rail, which is there on screens other than the library.
@HiltViewModel
class AddBooksViewModel @Inject constructor(private val importRepository: ImportRepository) : ViewModel() {
    fun onFilesPicked(uris: List<String>) = importRepository.importFiles(uris)

    fun onFolderPicked(treeUri: String) = importRepository.addFolder(treeUri)
}
