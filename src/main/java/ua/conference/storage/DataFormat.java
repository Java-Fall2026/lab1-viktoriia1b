package ua.conference.storage;

import java.nio.file.Path;
import java.util.Locale;

public enum DataFormat {
    JSON, YAML;

    public static DataFormat fromPath(Path file) {
        if (file == null || file.getFileName() == null) {
            throw new IllegalArgumentException("File path must include a supported extension");
        }
        String fileName = file.getFileName().toString();
        int extensionIndex = fileName.lastIndexOf('.');
        if (extensionIndex < 0 || extensionIndex == fileName.length() - 1) {
            throw new IllegalArgumentException("File path must include a supported extension");
        }
        return switch (fileName.substring(extensionIndex + 1).toLowerCase(Locale.ROOT)) {
            case "json" -> JSON;
            case "yaml", "yml" -> YAML;
            default -> throw new IllegalArgumentException(
                    "Unsupported data file extension: " + fileName.substring(extensionIndex));
        };
    }
}
