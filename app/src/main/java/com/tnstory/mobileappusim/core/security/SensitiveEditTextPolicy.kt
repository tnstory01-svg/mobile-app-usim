package com.tnstory.mobileappusim.core.security

import android.annotation.SuppressLint
import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText

/**
 * EditText subclass blocking clipboard copy/cut/share/copyUrl context menu commands
 * (including hardware keyboard shortcuts such as Ctrl+C / Ctrl+X).
 */
// Pure Compose app using android:Theme.Material.Light.NoActionBar without a direct AppCompat
// dependency; AppCompat is only present transitively via ML Kit/Play Services.
@SuppressLint("AppCompatCustomView")
class SensitiveEditText(context: Context) : EditText(context) {
    override fun getFreezesText(): Boolean = false

    override fun onTextContextMenuItem(id: Int): Boolean {
        if (id in SensitiveEditTextPolicy.BLOCKED_CONTEXT_MENU_IDS) {
            return false
        }
        return super.onTextContextMenuItem(id)
    }
}

/**
 * ActionMode callback stripping Copy, Cut, Share, TextAssist, Autofill, and third-party
 * ACTION_PROCESS_TEXT items so raw activation codes cannot be exfiltrated via selection menus.
 */
class RestrictExfiltrationActionModeCallback : ActionMode.Callback {
    override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
        if (menu == null) return false
        stripDisallowedItems(menu)
        return menu.hasVisibleItems()
    }

    override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
        if (menu != null) {
            stripDisallowedItems(menu)
        }
        return true
    }

    override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean = false

    override fun onDestroyActionMode(mode: ActionMode?) = Unit

    private fun stripDisallowedItems(menu: Menu) {
        val idsToRemove = mutableListOf<Int>()
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            if (item.itemId !in SensitiveEditTextPolicy.ALLOWED_MENU_IDS) {
                idsToRemove.add(item.itemId)
            }
        }
        for (id in idsToRemove) {
            menu.removeItem(id)
        }
    }
}

/** Central policy configuring ephemeral, non-exportable manual activation input fields. */
object SensitiveEditTextPolicy {
    const val MAX_MANUAL_INPUT_LENGTH: Int = 2048

    val ALLOWED_MENU_IDS: Set<Int> = setOf(
        android.R.id.paste,
        android.R.id.pasteAsPlainText,
    )

    val BLOCKED_CONTEXT_MENU_IDS: Set<Int> = setOf(
        android.R.id.copy,
        android.R.id.cut,
        android.R.id.shareText,
        android.R.id.copyUrl,
    )

    fun configure(editText: EditText) {
        val callback = RestrictExfiltrationActionModeCallback()
        editText.isSaveEnabled = false
        editText.setFreezesText(false)
        editText.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        editText.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        editText.imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_ACTION_DONE
        editText.filters = arrayOf(InputFilter.LengthFilter(MAX_MANUAL_INPUT_LENGTH))
        editText.customSelectionActionModeCallback = callback
        editText.customInsertionActionModeCallback = callback
    }
}
