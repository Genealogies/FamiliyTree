# Release builds

Run **Actions > Release builds > Run workflow** and select the branch or tag to
build. Pushing a tag matching `v*` (for example, `v1.0.0`) also starts the workflow.
The Android and iOS jobs run independently, using Release configuration.

Download the artifacts from the workflow run's **Artifacts** section:

| Artifact | Contents | Usage |
|---|---|---|
| `android-release-unsigned` | Unsigned release APK | Sign with your Android release key before installing or distributing. |
| `ios-release-unsigned` | `FamilyTree.xcarchive.zip` for physical iOS devices (arm64) | Extract and sign/export with your Apple certificates and provisioning profile before installing or distributing. Not a simulator app or an installable IPA. |

Artifacts are retained for 30 days. The iOS archive is zipped before upload to
preserve bundle permissions and symlinks. No signing secrets are needed for these
builds, and nothing is published to GitHub Releases, Google Play, or App Store
Connect. Tags do not change app version numbers; update the Android and Xcode
version settings before tagging a release. This workflow builds artifacts only;
the separate **Build and test** workflow performs PR verification.
