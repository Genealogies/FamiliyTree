# Release builds

Run **Actions > Release builds > Run workflow** and select the branch or tag to
build. Pushing any tag also starts the workflow; release tags must be stable
versions such as `0.1` or `1.0.0`. The Android and iOS jobs run independently,
using Release configuration.

Download the artifacts from the workflow run's **Artifacts** section:

| Artifact | Contents | Usage |
|---|---|---|
| `android-release` | Signed `FamilyTree-release.apk` | Install directly, or update an installation signed with the same key. |
| `ios-release-unsigned` | `FamilyTree.xcarchive.zip` for physical iOS devices (arm64) | Extract and sign/export with your Apple certificates and provisioning profile before installing or distributing. Not a simulator app or an installable IPA. |

Artifacts are retained for 30 days. The iOS archive is zipped before upload to
preserve bundle permissions and symlinks. No signing secrets are needed for these
builds on iOS, but both builds need `CRYPT_PASS` to decrypt their input files. When both builds
succeed, tag builds also publish both files to a GitHub Release with generated
release notes; branch builds only upload artifacts. The iOS archive is unsigned
and is not notarized or ready to install. Nothing is published to Google Play or
App Store Connect. The separate **Build and test** workflow performs PR
verification.

## Android signing and updates

The workflow uses the repository Actions secret `CRYPT_PASS` to decrypt
`signing/release.keystore.enc`, `signing/keystore.properties.enc`, and the other
build inputs. The decrypted properties file supplies `storePassword`, `keyAlias`,
and `keyPassword` to the Android release build. The Android job removes decrypted
files even when the build fails. Never commit decrypted files or passwords.

Use stable tags `MAJOR.MINOR` or `MAJOR.MINOR.PATCH`, for example `0.1` or
`1.2.3`; a `v` prefix is also supported. Other tags start the workflow but fail
Android version validation and are not published. A missing patch is treated as
zero, so tag `0.1` produces Android version `0.1.0`. Tags `0.1` and `0.1.0`
therefore represent the same Android version and must not be used for separate
updates. The version code is `major * 1000000 + minor * 1000 + patch`. Major is
limited to 0..2099, minor and patch to 0..999; `0.0.0` is not allowed. Increase
the version for every update. Manual branch builds use the workflow's `version`
input, with the same optional patch. Xcode version settings remain unchanged.

Android checks public releases in `Genealogies/FamiliyTree` at launch. **Menu >
Check for updates** forces another check and reports when no update is available.
iOS has neither the check nor the menu item. Only stable semantic versions are
considered, and a newer release must contain `FamilyTree-release.apk`. A download
opens in the browser; installation remains subject to Android's confirmation and
install-from-unknown-sources permission. Debug APKs use a different key and cannot
be updated by release APKs without uninstalling first (which removes local data).

The Android integration uses `githubAppUpdate` 2.5's `checkWithDialog` for both
startup and manual checks, including its numeric version comparison and download
dialog. For example, `v1.10.0` correctly succeeds `v1.9.0`; there is no app-owned
version comparator or network client. Checks are lifecycle-bound and concurrent
requests are prevented. No token is embedded in the app. Publish stable releases
in increasing version order, since the library checks the first release returned
by GitHub.

The dependency requires Kotlin 2.4.21 and Android compile SDK 37 (SDK package
`platforms;android-37.0`, build tools 37.0.0 in CI). Android's minimum and target
SDKs remain 24 and 35, respectively.

For a local signed build, set `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`,
and `ANDROID_KEY_PASSWORD` in the environment, provide
`signing/release.keystore`, then run:

```sh
./gradlew :composeApp:assembleRelease -PreleaseVersion=1.2.3
```

Without signing variables, local release builds remain unsigned.
Alternatively, after decrypting the files, pass
`-PandroidSigningProperties=signing/keystore.properties` to use the properties
file. Environment variables take precedence over values in the file.
