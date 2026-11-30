# WP 7 measurements

How the figures in the top-level README were taken, so they can be taken again.

## The workspace

AdocFoundry's own documentation at `v0.17.0` (906fa2c5): its `antora-playbook.yml` and `src/docs`, copied into a new folder, made a Git repository and committed (Antora's `branches: HEAD` needs one). Nothing else from the AdocFoundry repository is in it, so `check` sees only the `adocfoundry` component, with the playbook's attributes.

Add to that folder:

- `build.gradle`, `settings.gradle` and `antora-assembler.yml` from here, and this repository's Gradle wrapper;
- `antora-playbook-pdf.yml`: a copy of `antora-playbook.yml` with `- require: "@antora/pdf-extension"` added first under `antora.extensions`;
- beside the folder, `asciidoctor-pdf-command.txt`: the command Assembler logs at level `debug` ("Running external command to export assembly"), with ` -` added, since Assembler passes the assembly on standard input.

Run `./gradlew publishToMavenLocal` in this repository, then each task once (`adocfoundryCheck`, `adocfoundryPdfDocs`, `antora`, `antora -Pplaybook=antora-playbook-pdf.yml`) so every download is done, then:

```sh
python3 measure.py <folder> --cold 3 --warm 5 --setup
```

It writes `results.json` beside the folder; the one here is the run the README reports.

## Definitions

- **Cold:** no Gradle daemon (`--stop` first), the task's outputs deleted, and AdocFoundry's diagram cache (`.cache/adocfoundry`) deleted. Downloads stay: the CLI, Node.js, the npm packages and Antora's UI bundle.
- **Warm:** the daemon up and the last run's outputs in place, with the task made to run: the plugin's with `--rerun`, while `antora` runs every time.
- **Up to date:** the plugin's task with nothing changed, so Gradle skips it.
- **First download:** one run with the daemon up, after deleting the CLI from the Gradle user home, or Node.js, the npm packages and Antora's cache.

Every timed run is checked: the exit code, that the task executed (or was up to date), that its output was written, and for the plugin's PDF that the CLI reported 588 pages.
