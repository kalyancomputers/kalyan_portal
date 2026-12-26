package com.kalyancomputers.portal.sharing;

import java.time.Instant;

/**
 * For someone without a login, so it says nothing about the project.
 *
 * @param fileName only when the PDF may be downloaded
 */
record SharedDocumentResponse(String name, Instant validUntil, boolean mayDownload, String fileName) {
}
