package ch.wisv.events.core.exception.normal;

import ch.wisv.events.core.exception.LogLevelEnum;

/**
 * Thrown when a committee cannot be created, changed or deleted.
 */
public class CommitteeInvalidException extends EventsException {

    /**
     * CommitteeInvalidException.
     *
     * @param message of type String
     */
    public CommitteeInvalidException(String message) {
        super(LogLevelEnum.WARN, message);
    }
}
