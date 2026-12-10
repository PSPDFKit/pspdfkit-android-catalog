/*
 *   Copyright © 2026 PSPDFKit GmbH. All rights reserved.
 *
 *   The PSPDFKit Sample applications are licensed with a modified BSD license.
 *   Please see License for details. This notice may not be removed from this file.
 */
@file:OptIn(io.nutrient.ExperimentalNutrientApi::class)

package com.pspdfkit.catalog.examples.kotlin

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pspdfkit.catalog.R
import com.pspdfkit.catalog.SdkExample
import com.pspdfkit.catalog.tasks.ExtractAssetTask
import com.pspdfkit.configuration.activity.PdfActivityConfiguration
import com.pspdfkit.ui.PdfActivity
import com.pspdfkit.ui.PdfActivityIntentBuilder
import io.nutrient.ui.inspector.InspectorCustomizer
import io.nutrient.ui.inspector.InspectorEvent
import io.nutrient.ui.inspector.InspectorItem
import io.nutrient.ui.inspector.InspectorItemKey
import io.nutrient.ui.inspector.InspectorItemKeys
import io.nutrient.ui.inspector.InspectorSection
import io.nutrient.ui.inspector.InspectorTarget

/** Customizes the rows of the default property inspector. */
class ComposeInspectorCustomizationExample(context: Context) :
    SdkExample(
        context,
        R.string.composeInspectorCustomizationTitle,
        R.string.composeInspectorCustomizationDescription,
    ) {
    override fun launchExample(context: Context, configuration: PdfActivityConfiguration.Builder) {
        // The customizer only applies to the Compose inspector, so ignore the Catalog's legacy inspector setting.
        @Suppress("DEPRECATION")
        configuration.setLegacyPropertyInspectorEnabled(false)
        ExtractAssetTask.extract(WELCOME_DOC, title, context) { file ->
            context.startActivity(
                PdfActivityIntentBuilder.fromUri(context, Uri.fromFile(file))
                    .configuration(configuration.build()).activityClass(DefaultInspectorCustomizationActivity::class.java)
                    .build(),
            )
        }
    }
}

/**
 * Hides, reorders and restyles rows of the default inspector, and adds a row of its own. Which properties a tool
 * offers and their default values come from the annotation configuration (see [AnnotationConfigurationExample]);
 * the customizer only changes how the inspector presents them.
 */
class DefaultInspectorCustomizationActivity : PdfActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The customizer is not saved with the activity, so install it on every creation.
        inspectorCustomizer = object : InspectorCustomizer {
            override fun sections(target: InspectorTarget, defaults: List<InspectorSection>): List<InspectorSection> {
                val rows = defaults.map { section ->
                    // Keep the SDK's rows: hide opacity and show the color first.
                    InspectorSection(
                        section.key,
                        section.items.filterNot { it.key == InspectorItemKeys.opacity }
                            .sortedBy { if (it is InspectorItem.Color) 0 else 1 },
                        section.leadingSpace,
                        section.dividerAfter,
                    )
                }
                // Our own row, for selected annotations only. Custom rows use keys in our own namespace.
                if (target !is InspectorTarget.Selection) return rows
                // The SDK doesn't gate custom rows, so disable ours where it rejects its own edits too.
                val editable = target.annotations.none { it.isLocked }
                return rows + InspectorSection(
                    InspectorItemKey.custom(NAMESPACE, "actions"),
                    listOf(InspectorItem.Custom(BRAND_COLOR, getString(R.string.composeInspectorBrandColor), null, editable)),
                )
            }

            @Composable
            override fun ItemContent(
                item: InspectorItem,
                bindingId: Long,
                onEvent: (InspectorEvent) -> Unit,
                default: @Composable () -> Unit,
            ) {
                when {
                    // Custom rows have no default rendering.
                    item.key == BRAND_COLOR -> TextButton(enabled = item.enabled, onClick = {
                        onEvent(InspectorEvent.CustomAction(bindingId, BRAND_COLOR, "apply"))
                    }) {
                        Text(item.label)
                    }

                    // Built-in rows keep their SDK behavior when wrapped around default().
                    item is InspectorItem.Slider -> Box(Modifier.border(1.dp, MaterialTheme.colorScheme.primary).padding(8.dp)) {
                        default()
                    }

                    else -> default()
                }
            }

            override fun onCustomEvent(target: InspectorTarget, event: InspectorEvent.CustomAction): Boolean {
                if (event.key != BRAND_COLOR || target !is InspectorTarget.Selection) return false
                // The SDK never writes custom rows, so change the annotations ourselves. This edit is also not an
                // undo step: an app that wants Undo to cover its own rows has to record the edit itself.
                val fragment = requirePdfFragment()
                target.annotations.forEach {
                    it.color = BRAND_COLOR_VALUE
                    fragment.notifyAnnotationHasChanged(it)
                }
                return true
            }
        }
    }

    private companion object {
        const val NAMESPACE = "com.pspdfkit.catalog.inspector"
        val BRAND_COLOR = InspectorItemKey.custom(NAMESPACE, "brandColor")
        const val BRAND_COLOR_VALUE = 0xFF6B4EFF.toInt()
    }
}
