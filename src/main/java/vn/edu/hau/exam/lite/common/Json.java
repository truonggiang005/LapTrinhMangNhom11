package vn.edu.hau.exam.lite.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;

/** Chuyển Message <-> chuỗi JSON 1 dòng. */
public final class Json {
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private Json() { }

    public static String toLine(Object m) {
        try {
            return MAPPER.writeValueAsString(m);   // JSON gọn, xuống dòng trong chuỗi được escape thành \n
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Message parse(String line) throws IOException {
        return MAPPER.readValue(line, Message.class);
    }

    public static <T> List<T> parseList(String json, Class<T> elementType) throws IOException {
        return MAPPER.readValue(json, MAPPER.getTypeFactory().constructCollectionType(List.class, elementType));
    }
}
