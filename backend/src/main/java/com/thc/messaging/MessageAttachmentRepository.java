package com.thc.messaging;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface MessageAttachmentRepository extends MongoRepository<MessageAttachment, String> {
}
