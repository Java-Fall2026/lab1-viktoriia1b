package ua.conference.json;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import ua.conference.model.Event;
import ua.conference.model.Venue;

public final class ObjectMapperFactory {
    private ObjectMapperFactory() {
    }

    public static ObjectMapper createJsonMapper() {
        return configure(new ObjectMapper());
    }

    public static ObjectMapper createYamlMapper() {
        return configure(new ObjectMapper(new YAMLFactory()));
    }

    private static ObjectMapper configure(ObjectMapper mapper) {
        mapper.registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        mapper.addMixIn(Event.class, IgnoreCreatedAtMixin.class);
        mapper.addMixIn(Venue.class, IgnoreCreatedAtMixin.class);
        return mapper;
    }

    @JsonIgnoreProperties("createdAt")
    private abstract static class IgnoreCreatedAtMixin {
    }
}
