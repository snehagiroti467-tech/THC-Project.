package com.thc;

import de.bwaldvogel.mongo.MongoServer;
import de.bwaldvogel.mongo.MongoVersion;
import de.bwaldvogel.mongo.backend.memory.MemoryBackend;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.InetSocketAddress;
import java.util.List;

public abstract class AbstractMongoIntegrationTest {

    private static final MongoServer MONGO_SERVER;
    private static final String CONNECTION_STRING;

    static {
        MongoVersion compatVersion = new MongoVersion() {
            @Override
            public List<Integer> getVersionArray() {
                return List.of(5, 0, 0);
            }

            @Override
            public int getWireVersion() {
                return 13;
            }
        };
        MONGO_SERVER = new MongoServer(new MemoryBackend().version(compatVersion));
        InetSocketAddress addr = MONGO_SERVER.bind();
        CONNECTION_STRING = "mongodb://" + addr.getHostString() + ":" + addr.getPort() + "/thc_test";
        Runtime.getRuntime().addShutdownHook(new Thread(MONGO_SERVER::shutdownNow));
    }

    @DynamicPropertySource
    static void registerMongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> CONNECTION_STRING);
    }
}
