package ch.wisv.events.admin.utils;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Turns the paging parameters of a DataTables server-side request
 * (https://datatables.net/manual/server-side#Sent-parameters) into a {@link Pageable}.
 */
public final class DataTablesPaging {

    /** Largest page a client may request. */
    public static final int MAX_PAGE_SIZE = 200;

    private DataTablesPaging() {
    }

    /**
     * Build a Pageable from DataTables' {@code start} and {@code length}.
     *
     * @param start  offset of the first row
     * @param length page size, 1..{@value #MAX_PAGE_SIZE}
     * @param sort   sort to apply
     * @return Pageable for that page
     * @throws ResponseStatusException 400 when length is out of range or start is not a multiple of length (a Pageable
     *                                 can only express aligned offsets, so anything else would return the wrong rows)
     */
    public static Pageable pageable(int start, int length, Sort sort) {
        if (length < 1 || length > MAX_PAGE_SIZE || start < 0 || start % length != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "length must be 1.." + MAX_PAGE_SIZE + " and start a non-negative multiple of length");
        }
        return PageRequest.of(start / length, length, sort);
    }

    /**
     * Sort direction from DataTables' {@code order[0][dir]}.
     *
     * @param dir "asc" or "desc"
     * @return ASC for "asc" (any case), DESC otherwise
     */
    public static Sort.Direction direction(String dir) {
        return "asc".equalsIgnoreCase(dir) ? Sort.Direction.ASC : Sort.Direction.DESC;
    }

    /**
     * Whether DataTables sent a search value.
     *
     * @param search value of {@code search[value]}
     * @return true when it is non-blank
     */
    public static boolean isSearch(String search) {
        return search != null && !search.isBlank();
    }
}
