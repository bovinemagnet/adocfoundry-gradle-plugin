package io.github.bovinemagnet.adocfoundry.tool;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;

class ReleaseAssetsTest {

    private static final Platform LINUX = Platform.of("Linux", "amd64");

    @Test
    void buildsReleaseUrls() {
        String base = "https://github.com/bovinemagnet/AdocFoundry/releases/download";

        assertThat(ReleaseAssets.assetUri(base, "0.15.0", LINUX)).isEqualTo(URI.create(
                base + "/v0.15.0/adocfoundry-cli-0.15.0-linux-x86_64.tar.gz"));
        assertThat(ReleaseAssets.sumsUri(base, "0.15.0")).isEqualTo(URI.create(base + "/v0.15.0/SHA256SUMS"));
    }

    @Test
    void toleratesATrailingSlash() {
        assertThat(ReleaseAssets.sumsUri("https://mirror.example/releases/", "0.15.0"))
                .isEqualTo(URI.create("https://mirror.example/releases/v0.15.0/SHA256SUMS"));
    }

    @Test
    void windowsTakesTheStandaloneZipFrom0170() {
        Platform x64 = Platform.of("Windows 11", "amd64");
        Platform arm64 = Platform.of("Windows 11", "arm64");

        assertThat(ReleaseAssets.assetName("0.17.0", x64)).isEqualTo("adocfoundry-cli-0.17.0-windows-x64.zip");
        assertThat(ReleaseAssets.assetName("0.17.0", arm64)).isEqualTo("adocfoundry-cli-0.17.0-windows-arm64.zip");
        assertThat(ReleaseAssets.assetName("0.18.2", x64)).isEqualTo("adocfoundry-cli-0.18.2-windows-x64.zip");
        assertThat(ReleaseAssets.assetName("1.0.0", x64)).isEqualTo("adocfoundry-cli-1.0.0-windows-x64.zip");
    }

    @Test
    void windowsTakesTheApplicationZipBefore0170() {
        Platform x64 = Platform.of("Windows 11", "amd64");

        assertThat(ReleaseAssets.assetName("0.15.0", x64)).isEqualTo("AdocFoundry-0.15.0-windows-x64.zip");
        assertThat(ReleaseAssets.assetName("0.16.0", x64)).isEqualTo("AdocFoundry-0.16.0-windows-x64.zip");
        assertThat(ReleaseAssets.assetName("0.16.9", Platform.of("Windows 11", "arm64")))
                .isEqualTo("AdocFoundry-0.16.9-windows-arm64.zip");
    }

    @Test
    void otherPlatformsAreTheSameForEveryVersion() {
        assertThat(ReleaseAssets.assetName("0.16.0", LINUX)).isEqualTo("adocfoundry-cli-0.16.0-linux-x86_64.tar.gz");
        assertThat(ReleaseAssets.assetName("0.17.0", LINUX)).isEqualTo("adocfoundry-cli-0.17.0-linux-x86_64.tar.gz");
    }

    @Test
    void zipsOnlyOnWindows() {
        assertThat(ReleaseAssets.isZip(Platform.of("Windows 11", "amd64"))).isTrue();
        assertThat(ReleaseAssets.isZip(LINUX)).isFalse();
    }
}
