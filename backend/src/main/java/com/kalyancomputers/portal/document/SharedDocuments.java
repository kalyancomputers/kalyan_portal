package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.common.security.CurrentUser;
import java.util.Optional;

/** What the temporary links need from the document module. Only current documents of projects in use are shared. */
public interface SharedDocuments {

    record SharedDocument(Long id, String name, String fileName, String projectCode) {
    }

    /** Fails with the reason when this document cannot be shared. */
    SharedDocument checkMayBeShared(Long id, CurrentUser admin);

    /** For someone with a valid link. Empty when the document cannot be shared any more. */
    Optional<SharedDocument> findShared(Long id);

    /** For someone with a valid link. Empty when the document cannot be shared any more. */
    Optional<byte[]> readShared(Long id);
}
