package com.kalyancomputers.portal.common.storage;

import org.springframework.core.io.Resource;

/** Keeps the uploaded files. All methods throw a StorageException that says what is wrong. */
public interface FileStorage {

    /** Returns the ID under which the file can be read again. */
    String save(String folder, String fileName, Resource pdf);

    byte[] read(String id);

    /** Only for an upload that is not used after all. */
    void delete(String id);
}
