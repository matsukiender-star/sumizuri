package com.sumizuri.app.feature.library.shelves

import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.model.Status
import com.sumizuri.app.data.model.library.Category
import com.sumizuri.app.data.model.library.SortRule
import com.sumizuri.app.data.model.library.shelf.ShelfCondition
import com.sumizuri.app.data.model.rules.OwnRules
import com.sumizuri.app.navigation.bar.NavGlyph

// Everything the page of a shelf can change, handed over together when it is saved.
internal class ShelfEdit(
    val name: String,
    val rules: OwnRules,
    val kind: Kind?,
    val rule: SortRule?,
    val status: Status?,
    val conditions: List<ShelfCondition>,
    val matchAll: Boolean,
    val adult: Boolean,
    val icon: NavGlyph?,
    val hidden: Boolean,
    val most: Int,
) {
    // Whether anything here is not what the shelf has now.
    fun differsFrom(shelf: Category): Boolean =
        name.trim() != shelf.name || rules != shelf.rules || kind != shelf.kind || rule != shelf.rule ||
            status != shelf.status || conditions != shelf.conditions || matchAll != shelf.matchAll ||
            adult != shelf.adult || icon != shelf.icon || hidden != shelf.hidden || most != shelf.most
}

// What the page of the shelves can ask for.
internal class ShelfCalls(
    val onAdd: (String, Kind?) -> Unit,
    val onReorder: (List<Long>) -> Unit,
    // Opens the page of one shelf.
    val onEdit: (Long) -> Unit,
)
