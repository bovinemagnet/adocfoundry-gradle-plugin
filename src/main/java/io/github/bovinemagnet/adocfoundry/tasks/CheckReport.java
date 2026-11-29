package io.github.bovinemagnet.adocfoundry.tasks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.gradle.api.GradleException;

/**
 * Reads what {@code check --format json} prints: from 0.16.0 an object of {@code schema_version}
 * 1 whose {@code diagnostics} are the entries, before it the bare array of them
 * (AdocFoundry#807). Unknown fields are ignored and missing ones left empty.
 */
public final class CheckReport {

    /** The {@code schema_version} this reader understands. */
    static final long SCHEMA_VERSION = 1;

    private CheckReport() {}

    /**
     * Reads the report.
     *
     * @param json the CLI's standard output
     * @return the diagnostics, in the CLI's order
     * @throws GradleException when the output is neither the versioned report nor an array of
     *     diagnostics, or is a report of another schema version
     */
    public static List<Diagnostic> parse(String json) {
        Object value = Json.parse(json);
        if (value instanceof Map<?, ?> report) {
            Object version = report.get("schema_version");
            if (!(version instanceof Long number) || number != SCHEMA_VERSION) {
                throw new GradleException("adocfoundry-cli check printed a report of schema_version " + version
                        + "; this plugin reads " + SCHEMA_VERSION + ". Use a newer plugin, or an older toolVersion.");
            }
            value = report.get("diagnostics");
        }
        if (!(value instanceof List<?> entries)) {
            throw new GradleException("adocfoundry-cli check printed JSON that is not a report of diagnostics.");
        }
        List<Diagnostic> diagnostics = new ArrayList<>();
        for (Object entry : entries) {
            if (entry instanceof Map<?, ?> fields) {
                diagnostics.add(new Diagnostic(
                        text(fields.get("path")),
                        number(fields.get("line")),
                        number(fields.get("column")),
                        text(fields.get("severity")),
                        text(fields.get("code")),
                        text(fields.get("message"))));
            }
        }
        return diagnostics;
    }

    static String text(Object value) {
        return value instanceof String string ? string : "";
    }

    static long number(Object value) {
        return value instanceof Number number ? number.longValue() : 0;
    }
}
