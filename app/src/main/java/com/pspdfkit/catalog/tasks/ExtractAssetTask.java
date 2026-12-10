/*
 *   Copyright © 2014-2026 PSPDFKit GmbH. All rights reserved.
 *
 *   The PSPDFKit Sample applications are licensed with a modified BSD license.
 *   Please see License for details. This notice may not be removed from this file.
 */

package com.pspdfkit.catalog.tasks;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.pspdfkit.catalog.utils.StringUtils;
import com.pspdfkit.document.download.DownloadJob;
import com.pspdfkit.document.download.DownloadRequest;
import com.pspdfkit.document.download.source.AssetDownloadSource;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import java.io.File;
import java.io.IOException;
import java.util.regex.Pattern;

/**
 * Helper class for asynchronously pulling a PDF document from the app's assets into the internal
 * device storage.
 */
public class ExtractAssetTask {
    private static final String PREFS_NAME = "PSPDFCatalog.ExtractAssetTask";

    /**
     * When the installed APK was last updated. Extracted assets are deleted whenever this changes, so
     * an install over an older build never reopens a copy that build modified (for example a page
     * order saved by the document editor). The version code can't be used: it is the same for every
     * Catalog build.
     */
    private static final String PREF_LAST_UPDATE_TIME = "PSPDFCatalog.LAST_UPDATE_TIME";

    /** Every extracted asset lives under this directory, so cleaning up is deleting it. */
    private static final String EXTRACTED_ASSETS_DIR = "extracted-assets";

    /**
     * Name of an asset copy extracted by an older build straight into {@code getFilesDir()}:
     * {@code <asset>_<sha1 of example title>[.<extension>]}.
     */
    private static final Pattern LEGACY_EXTRACTED_ASSET = Pattern.compile(".+_[0-9a-f]{40}(\\.[^.]+)?");

    /**
     * Extracts the file at {@code assetPath} from the app's assets into the private app directory.
     *
     * @param assetPath Path pointing to a file inside the app's assets.
     * @param exampleTitle Title of the activity. This is used to keep separate copies of assets for
     *     every example.
     * @param context Context used to retrieve the referenced file from the app's assets.
     * @param listener A listener notified of extraction completion.
     */
    public static void extract(
            @NonNull final String assetPath,
            @NonNull final String exampleTitle,
            @NonNull final Context context,
            @Nullable final OnDocumentExtractedListener listener) {
        extract(assetPath, exampleTitle, context, false, listener);
    }

    /**
     * Extracts the file at {@code assetPath} from the app's assets into the private app directory.
     *
     * @param assetPath Path pointing to a file inside the app's assets.
     * @param exampleTitle Title of the activity. This is used to keep separate copies of assets for
     *     every example.
     * @param context Context used to retrieve the referenced file from the app's assets.
     * @param overwriteExisting Whether an existing file in the private app directory should be
     *     overwritten.
     * @param listener A listener notified of extraction completion.
     */
    public static void extract(
            @NonNull final String assetPath,
            @NonNull final String exampleTitle,
            @NonNull final Context context,
            final boolean overwriteExisting,
            @Nullable final OnDocumentExtractedListener listener) {
        extract(assetPath, exampleTitle, context, overwriteExisting, null, listener);
    }

    /**
     * Extracts the file at {@code assetPath} from the app's assets into the private app directory.
     *
     * @param assetPath Path pointing to a file inside the app's assets.
     * @param exampleTitle Title of the activity. This is used to keep separate copies of assets for
     *     every example.
     * @param context Context used to retrieve the referenced file from the app's assets.
     * @param overwriteExisting Whether an existing file in the private app directory should be
     *     overwritten.
     * @param fileExtension An optional file extension that should be used for the extracted file
     *     (otherwise the file will have a random extension).
     * @param listener A listener notified of extraction completion.
     */
    public static void extract(
            @NonNull final String assetPath,
            @NonNull final String exampleTitle,
            @NonNull final Context context,
            final boolean overwriteExisting,
            @Nullable final String fileExtension,
            @Nullable final OnDocumentExtractedListener listener) {
        extractAsync(assetPath, exampleTitle, context, overwriteExisting, fileExtension)
                .observeOn(AndroidSchedulers.mainThread())
                .doOnSuccess((file) -> {
                    if (listener != null) {
                        listener.onDocumentExtracted(file);
                    }
                })
                .subscribe();
    }

    /**
     * Extracts the file at {@code assetPath} from the app's assets into the private app directory.
     *
     * @param assetPath Path pointing to a file inside the app's assets.
     * @param exampleTitle Title of the activity. This is used to keep separate copies of assets for
     *     every example.
     * @param context Context used to retrieve the referenced file from the app's assets.
     * @param overwriteExisting Whether an existing file in the private app directory should be
     *     overwritten.
     * @param fileExtension An optional file extension that should be used for the extracted file
     *     (otherwise the file will have a random extension).
     * @return Single emitting the extracted file.
     */
    @NonNull
    public static Single<File> extractAsync(
            @NonNull final String assetPath,
            @NonNull final String exampleTitle,
            @NonNull final Context context,
            final boolean overwriteExisting,
            @Nullable final String fileExtension) {
        return Single.<File>create((emitter) -> {
                    cleanUpOldAssets(context);
                    final File outputFile;
                    if (fileExtension != null) {
                        outputFile = new File(
                                getExtractedAssetsDir(context),
                                assetPath + "_" + StringUtils.sha1(exampleTitle) + "." + fileExtension);
                    } else {
                        outputFile = new File(
                                getExtractedAssetsDir(context), assetPath + "_" + StringUtils.sha1(exampleTitle));
                    }
                    final DownloadRequest request = new DownloadRequest.Builder(context)
                            .source(new AssetDownloadSource(context, assetPath))
                            .outputFile(outputFile)
                            .overwriteExisting(overwriteExisting)
                            .build();
                    final DownloadJob job = DownloadJob.startDownload(request);
                    job.setProgressListener(new DownloadJob.ProgressListenerAdapter() {
                        @Override
                        public void onComplete(@NonNull File output) {
                            emitter.onSuccess(output);
                        }

                        @Override
                        public void onError(@NonNull Throwable exception) {
                            super.onError(exception);
                            emitter.tryOnError(exception);
                        }
                    });
                    emitter.setCancellable(job::cancel);
                })
                .subscribeOn(Schedulers.io());
    }

    @NonNull
    private static File getExtractedAssetsDir(@NonNull final Context context) {
        return new File(context.getFilesDir(), EXTRACTED_ASSETS_DIR);
    }

    /** Deletes all extracted assets if the app was installed or updated since they were extracted. */
    private static synchronized void cleanUpOldAssets(@NonNull final Context context) throws Exception {
        final SharedPreferences preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        final long lastUpdateTime =
                context.getPackageManager().getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
        if (preferences.getLong(PREF_LAST_UPDATE_TIME, -1L) == lastUpdateTime) return;

        final File extractedAssetsDir = getExtractedAssetsDir(context);
        if (extractedAssetsDir.exists() && !deleteRecursively(extractedAssetsDir)) {
            throw new IOException("Could not delete extracted assets in " + extractedAssetsDir);
        }
        final File[] legacyCopies = context.getFilesDir()
                .listFiles(file -> file.isFile()
                        && LEGACY_EXTRACTED_ASSET.matcher(file.getName()).matches());
        if (legacyCopies != null) {
            for (File legacyCopy : legacyCopies) {
                if (!legacyCopy.delete()) throw new IOException("Could not delete " + legacyCopy);
            }
        }
        preferences.edit().putLong(PREF_LAST_UPDATE_TIME, lastUpdateTime).apply();
    }

    private static boolean deleteRecursively(@NonNull final File file) {
        final File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                if (!deleteRecursively(child)) return false;
            }
        }
        return file.delete();
    }

    /** Listens for document extraction events. */
    public interface OnDocumentExtractedListener {
        /**
         * Called when there is a document extraction events.
         *
         * @param documentFile extracted {@link File}
         */
        void onDocumentExtracted(@NonNull File documentFile);
    }
}
