package io.github.bovinemagnet.adocfoundry.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;

class CheckReportTest {

    /** What adocfoundry-cli 0.15.0 printed for the broken-xref fixture, plus a field it may add later. */
    private static final String SAMPLE = """
            [
              {
                "path": "demo/modules/ROOT/pages/index.adoc",
                "range": {
                  "start": 77,
                  "end": 103
                },
                "line": 5,
                "column": 5,
                "severity": "warning",
                "code": "adoc.unresolved-xref-file",
                "message": "Unresolved AsciiDoc xref target: missing.adoc",
                "future": [true, null, 1.5e3, {"nested": "\\u00e9\\"quoted\\""}]
              }
            ]
            """;

    /** What adocfoundry-cli 0.16.0 printed for the broken-xref fixture, its root shortened. */
    private static final String VERSIONED = """
            {
              "schema_version": 1,
              "tool": {
                "name": "adocfoundry-cli",
                "version": "0.16.0"
              },
              "root": "/work/broken-xref",
              "summary": {
                "error": 0,
                "warning": 1,
                "info": 0
              },
              "diagnostics": [
                {
                  "path": "demo/modules/ROOT/pages/index.adoc",
                  "range": {
                    "start": 77,
                    "end": 103
                  },
                  "line": 5,
                  "column": 5,
                  "severity": "warning",
                  "code": "adoc.unresolved-xref-file",
                  "message": "Unresolved AsciiDoc xref target: missing.adoc"
                }
              ]
            }
            """;

    @Test
    void readsTheSample() {
        List<Diagnostic> diagnostics = CheckReport.parse(SAMPLE);

        assertThat(diagnostics).containsExactly(new Diagnostic(
                "demo/modules/ROOT/pages/index.adoc", 5, 5, "warning", "adoc.unresolved-xref-file",
                "Unresolved AsciiDoc xref target: missing.adoc"));
        assertThat(diagnostics.get(0).toString()).isEqualTo(
                "demo/modules/ROOT/pages/index.adoc:5:5: warning adoc.unresolved-xref-file"
                        + " Unresolved AsciiDoc xref target: missing.adoc");
    }

    @Test
    void readsAnEmptyReport() {
        assertThat(CheckReport.parse("[]\n")).isEmpty();
    }

    @Test
    void toleratesMissingFields() {
        assertThat(CheckReport.parse("[{\"path\": \"a.adoc\", \"severity\": \"error\"}]"))
                .containsExactly(new Diagnostic("a.adoc", 0, 0, "error", "", ""));
    }

    @Test
    void readsTheVersionedReport() {
        assertThat(CheckReport.parse(VERSIONED)).containsExactly(new Diagnostic(
                "demo/modules/ROOT/pages/index.adoc", 5, 5, "warning", "adoc.unresolved-xref-file",
                "Unresolved AsciiDoc xref target: missing.adoc"));
        assertThat(CheckReport.parse("{\"schema_version\": 1, \"diagnostics\": []}")).isEmpty();
    }

    @Test
    void refusesAnotherSchemaVersion() {
        assertThatThrownBy(() -> CheckReport.parse("{\"schema_version\": 2, \"diagnostics\": []}"))
                .isInstanceOf(GradleException.class)
                .hasMessageContaining("schema_version 2");
        assertThatThrownBy(() -> CheckReport.parse("{\"diagnostics\": []}"))
                .isInstanceOf(GradleException.class);
    }

    @Test
    void refusesWhatIsNotAReport() {
        assertThatThrownBy(() -> CheckReport.parse("{\"schema_version\": 1}"))
                .isInstanceOf(GradleException.class);
        assertThatThrownBy(() -> CheckReport.parse("\"diagnostics\""))
                .isInstanceOf(GradleException.class);
        assertThatThrownBy(() -> CheckReport.parse("[{"))
                .isInstanceOf(GradleException.class);
    }

    @Test
    void readsJsonValues() {
        assertThat(Json.parse("{\"a\": [1, -2.5, true, false, null, \"x\\ny\\t\\\\\\/\"]}"))
                .isEqualTo(java.util.Map.of("a", java.util.Arrays.asList(1L, -2.5, true, false, null, "x\ny\t\\/")));
    }
}
