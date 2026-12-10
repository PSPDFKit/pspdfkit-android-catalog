/*
 *   Copyright © 2018-2026 PSPDFKit GmbH. All rights reserved.
 *
 *   The PSPDFKit Sample applications are licensed with a modified BSD license.
 *   Please see License for details. This notice may not be removed from this file.
 */

package com.pspdfkit.catalog.examples.java;

import static com.pspdfkit.catalog.tasks.ExtractAssetTask.extract;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.IntentCompat;
import com.pspdfkit.catalog.R;
import com.pspdfkit.catalog.SdkExample;
import com.pspdfkit.catalog.ui.theming.ConfigurationThemeKt;
import com.pspdfkit.configuration.PdfConfiguration;
import com.pspdfkit.configuration.activity.PdfActivityConfiguration;
import com.pspdfkit.forms.ComboBoxFormElement;
import com.pspdfkit.forms.ListBoxFormElement;
import com.pspdfkit.ui.PdfFragment;
import com.pspdfkit.ui.forms.FormEditingBar;
import com.pspdfkit.ui.special_mode.controller.FormEditingController;
import com.pspdfkit.ui.special_mode.manager.FormManager;

/**
 * This example shows how to use form editing UI with custom activity that uses {@link PdfFragment}.
 */
public class FormEditingInFragmentExample extends SdkExample {

    public FormEditingInFragmentExample(@NonNull Context context) {
        super(context, R.string.formEditingInFragmentExampleTitle, R.string.formEditingInFragmentExampleDescription);
    }

    @Override
    public void launchExample(
            @NonNull final Context context, @NonNull final PdfActivityConfiguration.Builder configuration) {
        extract("Form-fields.pdf", getTitle(), context, documentFile -> {
            final Intent intent = new Intent(context, FormEditingInFragmentActivity.class);
            intent.putExtra(FormEditingInFragmentActivity.EXTRA_URI, Uri.fromFile(documentFile));
            intent.putExtra(FormEditingInFragmentActivity.EXTRA_CONFIGURATION, configuration.build());
            context.startActivity(intent);
        });
    }

    /**
     * This example shows how to incorporate editing UI into a custom activity built around {@link
     * PdfFragment}. This includes 2 UI components:
     *
     * <ul>
     *   <li>Form editing bar - helps with form filling, provides buttons for navigating between form
     *       elements when editing forms. Usually displayed above soft-keyboard or at the bottom of the
     *       screen. The activity adds and binds it.
     *   <li>Property inspector - the sheet showing options of choice form elements ({@link
     *       ComboBoxFormElement} and {@link ListBoxFormElement}), and the properties of a selected
     *       annotation when its popup's style button is tapped. The fragment shows it itself, above the
     *       form editing bar, because its configuration enables the fragment property inspector.
     * </ul>
     */
    public static class FormEditingInFragmentActivity extends AppCompatActivity
            implements FormManager.OnFormElementEditingModeChangeListener {

        public static final String EXTRA_URI = "FormEditingInFragmentActivity.DocumentUri";
        public static final String EXTRA_CONFIGURATION = "FormEditingInFragmentActivity.PdfActivityConfiguration";

        /** Fragment that displays the PDF document. */
        private PdfFragment fragment;

        /**
         * Auxiliary view that provides buttons for navigating between form fields in tab order,
         * clearing form field and finishing form editing.
         */
        private FormEditingBar formEditingBar;

        @Override
        protected void onCreate(@Nullable Bundle savedInstanceState) {
            // A plain activity hosting a PdfFragment doesn't get PdfActivity's theming, so it applies
            // the configured light or dark theme itself, and the system bar icons to match it. The
            // form editing bar takes its colors from this theme.
            final PdfActivityConfiguration activityConfiguration =
                    IntentCompat.getParcelableExtra(getIntent(), EXTRA_CONFIGURATION, PdfActivityConfiguration.class);
            final boolean night = ConfigurationThemeKt.applyConfigurationTheme(this, activityConfiguration);
            ConfigurationThemeKt.enableConfigurationEdgeToEdge(this, activityConfiguration, night, night);
            super.onCreate(savedInstanceState);
            setContentView(R.layout.activity_form_editing_fragment);
            setSupportActionBar(null);

            // Use this if you want to use form editing bar at the bottom of the screen.
            formEditingBar = findViewById(R.id.formEditingBar);

            // The actual document Uri is provided with the launching intent.
            // This is a check that the example is not accidentally launched without a document Uri.
            final Uri uri = IntentCompat.getParcelableExtra(getIntent(), EXTRA_URI, Uri.class);
            if (uri == null) {
                finish();
                return;
            }

            // PdfFragment configuration is provided with the launching intent. No PdfActivity hosts the
            // fragment here, so let it show the property inspector itself.
            @SuppressWarnings("deprecation") // Java has no named-argument PdfConfiguration.copy().
            final PdfConfiguration configuration = (activityConfiguration != null
                            ? new PdfConfiguration.Builder(activityConfiguration.getConfiguration())
                            : new PdfConfiguration.Builder())
                    .setFragmentPropertyInspectorEnabled(true)
                    .build();

            // Initialize PdfFragment now
            initPdfFragment(uri, configuration);
        }

        private void initPdfFragment(@NonNull Uri uri, @NonNull PdfConfiguration configuration) {
            // Initialize PdfFragment.
            fragment = (PdfFragment) getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
            if (fragment == null) {
                fragment = PdfFragment.newInstance(uri, configuration);
                getSupportFragmentManager()
                        .beginTransaction()
                        .add(R.id.fragmentContainer, fragment)
                        .commit();
            }

            // Register listener for form element editing mode changes. We'll use this to bind our form
            // editing UI to form editing controller.
            fragment.addOnFormElementEditingModeChangeListener(this);
        }

        @Override
        protected void onDestroy() {
            super.onDestroy();
            // onCreate finishes before creating the fragment when the intent has no document.
            if (fragment != null) fragment.removeOnFormElementEditingModeChangeListener(this);
        }

        @Override
        public void onEnterFormElementEditingMode(@NonNull FormEditingController controller) {
            // When entering the form editing mode we need to bind required UI components to provided
            // form editing controller.
            // This animates the form editing bar into view if necessary.
            formEditingBar.bindController(controller);
        }

        @Override
        public void onChangeFormElementEditingMode(@NonNull FormEditingController controller) {
            // Nothing to be done here, the bound form editing bar picks up the changes.
        }

        @Override
        public void onExitFormElementEditingMode(@NonNull FormEditingController controller) {
            // Once we're done with form editing, unbind the editing controller
            // from the UI, this will animate the form editing bar from view.
            formEditingBar.unbindController();
        }
    }
}
