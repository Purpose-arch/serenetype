package com.serenetype.keyboard.ime

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Size
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.inline.InlinePresentationSpec
import androidx.annotation.RequiresApi
import java.util.concurrent.Executor

internal object InlineSuggestionsBridge {

    @RequiresApi(Build.VERSION_CODES.R)
    fun buildRequest(context: Context): InlineSuggestionsRequest? {
        return runCatching {
            val density = context.resources.displayMetrics.density
            val minSize = Size((48 * density).toInt(), (32 * density).toInt())
            val maxSize = Size((220 * density).toInt(), (36 * density).toInt())
            val spec = InlinePresentationSpec.Builder(minSize, maxSize)
                .setStyle(Bundle.EMPTY)
                .build()
            InlineSuggestionsRequest.Builder(listOf(spec))
                .setMaxSuggestionCount(4)
                .build()
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    fun inflateResponse(
        context: Context,
        response: InlineSuggestionsResponse,
        executor: Executor,
        sessionGen: Int,
        currentSessionProvider: () -> Int,
        onChipsUpdated: (List<InlineAutofillChip>) -> Unit
    ): Boolean {
        val suggestions = response.inlineSuggestions
        if (suggestions.isEmpty()) {
            onChipsUpdated(emptyList())
            return true
        }
        val density = context.resources.displayMetrics.density
        val size = Size((180 * density).toInt(), (34 * density).toInt())
        val slots = arrayOfNulls<InlineAutofillChip>(suggestions.size)
        suggestions.forEachIndexed { index, suggestion ->
            runCatching {
                suggestion.inflate(context, size, executor) { view ->
                    if (view != null && sessionGen == currentSessionProvider()) {
                        slots[index] = InlineAutofillChip(id = "autofill_$index", view = view)
                        onChipsUpdated(slots.filterNotNull())
                    }
                }
            }
        }
        return true
    }
}
