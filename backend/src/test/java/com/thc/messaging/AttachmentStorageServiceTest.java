package com.thc.messaging;

import com.thc.exception.BadRequestException;
import com.thc.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AttachmentStorageServiceTest {

    @Test
    void rejectsDisallowedExtensionsAndLoadsStoredFile() {
        MessageAttachmentRepository repo = mock(MessageAttachmentRepository.class);
        AttachmentStorageService service = new AttachmentStorageService(repo);

        MockMultipartFile exe = new MockMultipartFile("file", "bad.exe", "application/octet-stream", new byte[]{1, 2});
        assertThatThrownBy(() -> service.store("c-1", exe))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported file type");

        MockMultipartFile pdf = new MockMultipartFile("file", "lab report.pdf", "application/pdf", new byte[]{1, 2, 3});
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        MessageAttachment saved = service.store("c-1", pdf);
        assertThat(saved.getFilename()).isEqualTo("lab_report.pdf");
        assertThat(saved.getSize()).isEqualTo(3);

        when(repo.findById("missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.load("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
