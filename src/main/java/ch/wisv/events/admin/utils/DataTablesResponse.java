package ch.wisv.events.admin.utils;

import java.util.List;

/**
 * Response body for a DataTables server-side processing request
 * (https://datatables.net/manual/server-side#Returned-data).
 *
 * @param draw            echo of the request's draw counter, so DataTables can discard out-of-order responses
 * @param recordsTotal    number of records without filtering
 * @param recordsFiltered number of records after applying the search
 * @param data            the rows of the requested page
 * @param <T>             row type
 */
public record DataTablesResponse<T>(int draw, long recordsTotal, long recordsFiltered, List<T> data) {
}
