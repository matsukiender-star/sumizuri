package com.sumizuri.app.feature.similar

// Where the titles of the sheet go: the page of one in the library, or a search of the sources by name and kind.
class SimilarOpen(val onOpen: (Long) -> Unit, val onSearch: (String, Int) -> Unit)
