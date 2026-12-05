# Releasing to Maven Central

This project publishes two artifacts to [Maven Central](https://central.sonatype.com/):

| Group ID                  | Artifact ID      |
| ------------------------- | ---------------- |
| `io.github.skytubeteam`   | `extractor`      |
| `io.github.skytubeteam`   | `timeago-parser` |

The `timeago-parser` artifact is published as well because `extractor` depends on it.
Both are released together and always share the same version.

Publishing uses the
[`com.vanniktech.maven.publish`](https://vanniktech.github.io/gradle-maven-publish-plugin/)
Gradle plugin (`0.37.0`). It talks to the [Sonatype Central Portal](https://central.sonatype.com/)
Publisher API directly: artifacts are uploaded to a deployment and released in one step, without
the deprecated OSSRH staging workflow.

Tooling is managed with [mise](https://mise.jdx.dev/). `.mise.toml` pins **Gradle 9.6.1** and
**Temurin JDK 17**, so run `mise install` before building.

## Prerequisites (one-time setup)

### 1. GPG signing key

Maven Central requires every artifact (POM, JAR, sources, javadoc) to be signed.

```bash
# Create a key if you do not have one (RSA 4096, no expiry is fine for this use case)
gpg --full-generate-key

# Find the key ID
gpg --list-secret-keys --keyid-format=long

# Publish the public key so Central can verify the signatures
gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
gpg --keyserver keys.openpgp.org --send-keys <KEY_ID>

# Export the ASCII-armored secret key for CI
gpg --armor --export-secret-keys <KEY_ID>
```

### 2. Central Portal namespace and user token

1. Create an account at <https://central.sonatype.com/>.
2. Register/verify the namespace `io.github.skytubeteam` on the
   [Namespaces](https://central.sonatype.com/publishing/namespaces) page. Since it is a
   GitHub-based `io.github.*` namespace, this is done by proving ownership of the
   `SkyTubeTeam` GitHub organization.
3. Enable snapshots for the namespace if you want the snapshot workflow to work.
4. Generate a **user token** at <https://central.sonatype.com/account> ("Generate User Token").
   Use the token username/password, not your normal Portal login, for Gradle.

### 3. GitHub Actions secrets

Add the following secrets to the repository (`Settings → Secrets and variables → Actions`):

| Secret                             | Value                                                            |
| ---------------------------------- | ---------------------------------------------------------------- |
| `PGP_PRIVATE_SIGNING_KEY`          | ASCII-armored secret key from `gpg --armor --export-secret-keys` |
| `PGP_PRIVATE_SIGNING_KEY_PASSWORD` | Passphrase of the signing key                                    |
| `MAVEN_CENTRAL_USERNAME`           | Portal user token username                                       |
| `MAVEN_CENTRAL_PASSWORD`           | Portal user token password                                       |

The snapshot workflow maps these to the property names the plugin expects:

```text
ORG_GRADLE_PROJECT_signingInMemoryKey          <- PGP_PRIVATE_SIGNING_KEY
ORG_GRADLE_PROJECT_signingInMemoryKeyPassword  <- PGP_PRIVATE_SIGNING_KEY_PASSWORD
ORG_GRADLE_PROJECT_mavenCentralUsername        <- MAVEN_CENTRAL_USERNAME
ORG_GRADLE_PROJECT_mavenCentralPassword        <- MAVEN_CENTRAL_PASSWORD
```

### 4. Local configuration (optional)

For publishing from your machine, put the portal credentials and the standard Gradle signing
properties in `~/.gradle/gradle.properties`:

```properties
mavenCentralUsername=<portal-user-token-username>
mavenCentralPassword=<portal-user-token-password>

signing.keyId=<last-8-hex-characters-of-the-key-fingerprint>
signing.password=<key-passphrase>
signing.secretKeyRingFile=/absolute/path/to/secring.gpg
```

`signing.secretKeyRingFile` must point to a binary secret keyring file. With GnuPG 2.1+ you can
export one with:

```bash
gpg --export-secret-keys --output ~/.gnupg/secring.gpg <KEY_ID>
```

The plugin reads these standard Gradle properties automatically. Alternatively you can use an
in-memory key with `signingInMemoryKey` / `signingInMemoryKeyPassword`.

## Versioning

The root build script derives the version as follows:

- **Release:** `-PreleaseVersion=<version>` (a leading `v` is stripped), so
  `-PreleaseVersion=v0.28.0` publishes `0.28.0`. Without the property the default in
  `build.gradle.kts` is used.
- **Snapshot:** `-Psnapshot=true` publishes `<short-commit-hash>-SNAPSHOT`.

Both subprojects inherit the root version and produce a single `maven` publication, so the
`extractor` POM always points at the matching `timeago-parser` version.

Published versions are immutable on Maven Central. Never re-use a version that has already
been released.

## Release procedure

1. Make sure `dev` (or the release branch) is green and the working tree is clean.
2. Create and push a signed tag for the release commit:

   ```bash
   git tag -s v0.28.0 -m "NewPipeExtractor 0.28.0"
   git push origin v0.28.0
   ```

3. Optionally verify the artifacts locally first (no credentials needed):

   ```bash
   gradle -PreleaseVersion=v0.28.0 publishToMavenLocal
   ```

   Inspect `~/.m2/repository/io/github/skytubeteam/extractor/0.28.0/` and the generated POMs
   (`extractor/build/publications/maven/pom-default.xml`).

4. Publish and release in one step:

   ```bash
   gradle -PreleaseVersion=v0.28.0 publishToMavenCentral
   ```

   `publishToMavenCentral` publishes both modules. The build is configured with
   `publishToMavenCentral(automaticRelease = true)`, so the plugin uploads a deployment to the
   Central Portal, waits until it is validated and then publishes it to Maven Central.

   If you want to review the deployment before it goes live, temporarily change the build to
   `publishToMavenCentral()` (manual release), upload with `publishToMavenCentral`, click
   "Publish" at <https://central.sonatype.com/publishing/deployments>, then restore the setting.

5. Watch the deployment on <https://central.sonatype.com/publishing/deployments>. Validation
   and synchronization to Maven Central usually take a few minutes. If validation fails, drop the
   deployment, fix the problem and release under a **new** version.

6. Verify the result:

   ```bash
   curl -fsSL \
     https://repo1.maven.org/maven2/io/github/skytubeteam/extractor/0.28.0/extractor-0.28.0.pom
   ```

7. Create a GitHub release for the tag, listing the published coordinates:

   ```text
   io.github.skytubeteam:extractor:0.28.0
   io.github.skytubeteam:timeago-parser:0.28.0
   ```

## Snapshot procedure

Snapshots are published automatically for every push to `dev` by
`.github/workflows/snapshot.yml`:

```bash
gradle -Psnapshot=true publishToMavenCentral
```

Because the version ends in `-SNAPSHOT`, the artifacts go to the Central Portal snapshot
repository (<https://central.sonatype.com/repository/maven-snapshots/>) instead of a release
deployment, so no release step is involved.

To publish a snapshot manually, run the same command with the four secrets above exported (or
with the corresponding `ORG_GRADLE_PROJECT_*` variables set).

## Troubleshooting

- **`401 Unauthorized`**: the username/password must be a Portal *user token*, not the normal
  Portal account password. Regenerate the token and update the secrets.
- **Namespace is not verified / `403`**: complete the `io.github.skytubeteam` verification in the
  Central Portal before publishing.
- **Missing signature / signature validation failed**: make sure the public part of the signing
  key was uploaded to a keyserver and that the in-memory key contains the full armored secret key
  including the `BEGIN PGP PRIVATE KEY BLOCK` header and footer.
- **Missing sources or javadoc JAR**: the plugin creates both automatically. Inspect
  `extractor/build/publications/maven/` and the local repository output before publishing.
- **Version already exists / `409 Conflict`**: Maven Central releases are immutable. Bump the
  version and release again; never retry with an already-published version.
- **Deployment failed validation**: fix the reported issue, drop the deployment in the Portal, and
  publish again under a new version.
