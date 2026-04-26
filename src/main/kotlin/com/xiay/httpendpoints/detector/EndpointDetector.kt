package com.xiay.httpendpoints.detector

import com.xiay.httpendpoints.model.HttpEndpoint
import com.intellij.psi.PsiFile

/**
 * Interface for detecting HTTP endpoints in Go code.
 * Each framework implementation should provide its own detector.
 */
interface EndpointDetector {
    /**
     * The framework this detector handles.
     */
    val framework: HttpEndpoint.Framework

    /**
     * Detect HTTP endpoints in the given PSI file.
     *
     * @param file The PSI file to scan
     * @return List of detected HTTP endpoints
     */
    fun detect(file: PsiFile): List<HttpEndpoint>

    /**
     * Check if this detector can handle the given file.
     * Default implementation always returns true.
     *
     * @param file The PSI file to check
     * @return true if this detector should process the file
     */
    fun canHandle(file: PsiFile): Boolean = true
}
