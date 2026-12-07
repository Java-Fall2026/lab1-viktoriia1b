package ua.conference.storage;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class FileStorage<T> {
    private final Class<T> type;
    private final ObjectMapper jsonMapper;
    private final ObjectMapper yamlMapper;

    public FileStorage(Class<T> type) {
        this.type = Objects.requireNonNull(type, "Type must not be null");
        this.jsonMapper = configure(new ObjectMapper());
        this.yamlMapper = configure(new ObjectMapper(new YAMLFactory()));
    }

    public List<T> load(Path file) throws IOException {
        ObjectMapper mapper = mapperFor(file);
        JavaType listType = mapper.getTypeFactory().constructCollectionType(List.class, type);
        List<T> result = mapper.readValue(file.toFile(), listType);
        if (result == null) {
            throw new IOException("Data file must contain a list");
        }
        return Collections.unmodifiableList(new ArrayList<>(result));
    }

    public void save(Path file, List<T> items) throws IOException {
        Objects.requireNonNull(items, "Items must not be null");
        ObjectMapper mapper = mapperFor(file);
        Path absoluteFile = file.toAbsolutePath();
        Path parent = absoluteFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        mapper.writerWithDefaultPrettyPrinter().writeValue(absoluteFile.toFile(), items);
    }

    private ObjectMapper mapperFor(Path file) {
        return switch (DataFormat.fromPath(file)) {
            case JSON -> jsonMapper;
            case YAML -> yamlMapper;
        };
    }

    private static ObjectMapper configure(ObjectMapper mapper) {
        return mapper.registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
}
