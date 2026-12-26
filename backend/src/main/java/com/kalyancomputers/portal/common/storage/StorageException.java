package com.kalyancomputers.portal.common.storage;

import com.kalyancomputers.portal.common.exception.ApiException;
import org.springframework.http.HttpStatus;

/** The file storage could not do its work. The message is shown to the user. */
public class StorageException extends ApiException {

    StorageException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }
}
