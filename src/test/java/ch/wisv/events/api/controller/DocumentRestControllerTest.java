package ch.wisv.events.api.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.document.Document;
import ch.wisv.events.core.service.document.DocumentService;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class DocumentRestControllerTest extends ControllerTest {

    private static final byte[] IMAGE = new byte[]{(byte) 0x89, 'P', 'N', 'G'};

    @Autowired
    private DocumentService documentService;

    private Document storeImage() {
        Document document = new Document();
        document.setFile(IMAGE);
        document.setFileName("0f8fad5b-d9cb-469f-a165-70867728950e");
        document.setFullName("image.png");
        document.setType("image/png");

        return documentService.storeDocument(document);
    }

    @Test
    public void testGetImageWithExtension() throws Exception {
        Document document = this.storeImage();

        // Event image URLs are stored as <fileName>.png.
        mockMvc.perform(get("/api/v1/documents/" + document.getFileName() + ".png").accept(MediaType.IMAGE_PNG))
                .andExpect(status().isOk())
                .andExpect(content().bytes(IMAGE));
    }

    @Test
    public void testGetImageWithoutExtension() throws Exception {
        Document document = this.storeImage();

        mockMvc.perform(get("/api/v1/documents/" + document.getFileName()).accept(MediaType.IMAGE_PNG))
                .andExpect(status().isOk())
                .andExpect(content().bytes(IMAGE));
    }

    @Test
    public void testGetUnknownImageIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/documents/does-not-exist.png").accept(MediaType.IMAGE_PNG))
                .andExpect(status().isNotFound());
    }
}
