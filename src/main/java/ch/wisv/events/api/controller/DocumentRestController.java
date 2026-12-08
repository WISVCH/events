package ch.wisv.events.api.controller;

import ch.wisv.events.core.exception.normal.DocumentNotFoundException;
import ch.wisv.events.core.service.document.DocumentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * DocumentRestController class.
 */
@RestController
@RequestMapping("/api/v1/documents")
public class DocumentRestController {

    /** DocumentService. */
    private final DocumentService documentService;

    /**
     * DocumentRestController.
     *
     * @param documentService of type DocumentService
     */
    public DocumentRestController(DocumentService documentService) {
        this.documentService = documentService;
    }

    /**
     * Get the document by name.
     *
     * @param name of type String
     *
     * @return of type byte[]
     */
    @ResponseBody
    @GetMapping(value = "/{name}", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] getImagePng(@PathVariable String name) {
        return this.getDocumentBytes(name);
    }

    /**
     * Get the document by name.
     *
     * @param name of type String
     *
     * @return of type byte[]
     */
    @ResponseBody
    @GetMapping(value = "/{name}", produces = MediaType.IMAGE_JPEG_VALUE)
    public byte[] getImageJpeg(@PathVariable String name) {
        return this.getDocumentBytes(name);
    }

    /**
     * Get the document Bytes.
     *
     * @param name of type String
     *
     * @return byte[]
     */
    private byte[] getDocumentBytes(String name) {
        // Image URLs end in an extension (<uuid>.png), but documents are stored by the bare UUID. Spring no longer
        // strips the extension from path variables, so remove it here.
        String fileName = name.replaceFirst("\\.[A-Za-z0-9]+$", "");

        try {
            return documentService.getDocumentByName(fileName).getFile();
        } catch (DocumentNotFoundException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
