# Releasing

## One-time setup (manual, cannot be automated)

> **Before the gated `publish.yml` reaches `main`** (the one with `environment: release`),
> steps 5 and 8 must be done: the `release` environment exists with a required reviewer, and
> private vulnerability reporting is on. Otherwise the first `v*` tag push makes GitHub
> auto-create `release` with no protection rules (the publish runs unapproved, on the
> repository-level secrets), and the report link in `SECURITY.md` returns 404.

1. Create the GitHub repository and wire the remote:
   `git remote add origin git@github.com:koza4e4ok/Orrery.git && git push -u origin main`
   (If the org/repo name differs, update `POM_URL`/`POM_SCM_*` in `gradle.properties` and the
   README badge first.)
2. Verify the `me.kozakov` namespace on the [Central Portal](https://central.sonatype.com/).
3. Generate a Central Portal **user token** (Account → Generate User Token).
4. Export an ASCII-armored GPG signing key:
   `gpg --armor --export-secret-keys <KEY_ID>`
5. Create the `release` environment (Settings → Environments → New environment: required
   reviewer, deployment tags limited to `v*`). Leave **Prevent self-review** off while the
   maintainer is the only reviewer: the person who pushes the tag could otherwise never
   approve the run. Add the five secrets used by `.github/workflows/publish.yml` **to that
   environment**, not to the repository:
   - `MAVEN_CENTRAL_USERNAME` / `MAVEN_CENTRAL_PASSWORD` — the user token pair
   - `SIGNING_KEY` — the armored secret key
   - `SIGNING_KEY_ID` — last 8 hex digits of the key fingerprint
   - `SIGNING_KEY_PASSWORD` — the key passphrase

   Then **delete the five repository-level secrets** (Settings → Secrets and variables →
   Actions → Repository secrets). Repository secrets stay readable by every workflow, so
   until they are gone the environment gates nothing.
6. To host the API docs: Settings → Pages → Source **GitHub Actions**, then in
   Settings → Environments → `github-pages` allow the `v*` tag pattern (by default
   the environment only accepts deployments from `main`). The `Docs` workflow
   (`.github/workflows/docs.yml`) then deploys Dokka to
   https://koza4e4ok.github.io/Orrery/ on every `v*` tag.
7. Protect release tags: Settings → Rules → Rulesets → new tag ruleset `release-tags` on
   `v*` (restrict creations, updates and deletions; only the maintainer may bypass).
8. Enable private vulnerability reporting (Settings → Advanced Security → Private
   vulnerability reporting); `SECURITY.md` links to its report form.

## Release flow

Releases are tagged on `main`, or on a `release/X.Y.x` maintenance branch when `main` already
carries the next minor's code (1.0.0 is cut from `v1.0.0-rc.1` on `release/1.0.x`; decision
0012). The guard accepts a tag on `main` or on the matching `release/X.Y.x` branch;
`release/X.Y.Z` names are release-PR head branches and do not count. Changes reach a
maintenance branch by reviewed PR, as on `main`.

1. Set `VERSION_NAME=X.Y.Z` (drop `-SNAPSHOT`) in `gradle.properties`; update `CHANGELOG.md`
   and the install snippets in `README.md` (`implementation(...)` lines and the
   version-catalog `orrery = "X.Y.Z"`).
2. Commit: `git commit -am "release: X.Y.Z"`.
3. Tag and push: `git tag vX.Y.Z && git push origin main vX.Y.Z` (on a maintenance branch,
   merge the release PR into `release/X.Y.x` and tag its merge commit:
   `git tag vX.Y.Z <merge-sha> && git push origin vX.Y.Z`).
4. The `guard` job (no environment, no secrets) runs first and checks that the tag is
   `v$VERSION_NAME` of a commit on `main` or `release/X.Y.x` (pinned to the version's
   major.minor) and not a `-SNAPSHOT`. Only then does the
   `publish` job wait for approval in the `release` environment; once approved it runs the
   release gate: `checkKotlinAbi`,
   `tools/api-compat.py --previous-of <tag>` (the dumps against the previous `v*` tag,
   enforcing, with `tools/api-compat-allow.txt`) and the Linux test tasks of `ci.yml`.
   A final tag (no `-` suffix) also gets `--forbid-entries`: it takes no allow-list
   entries at all. A tag that fails the gate never publishes: fix it on `main` and tag a
   new version.

   > The allow-list is generated from the 1.0 ledger (`docs/api-audit-1.0.md`, task 8) and
   > the map `tools/api-ledger-map.tsv`; CI fails if the committed file differs from
   > `python3 tools/api-compat.py --baseline-ref v0.9.2 --emit-removed --ledger-map
   > tools/api-ledger-map.tsv`. Every PR that changes the findings against `v0.9.2`
   > (tasks 9 and 10) regenerates it in the same PR.
   Then it builds, signs, uploads to the Central Portal, and releases automatically
   (`publishToMavenCentral(automaticRelease = true)`).

   > Runs share the concurrency group `publish` without cancelling each other, and a run
   > waiting for approval counts as in progress: an abandoned, never-approved tag run blocks
   > every later tag (and GitHub keeps only one pending run, so a third tag cancels the
   > second). Reject or cancel an abandoned run (Actions → the run → Cancel workflow) before
   > tagging again.
5. Bump `VERSION_NAME` to the next `X.Y.(Z+1)-SNAPSHOT`, update the snapshot version in the
   README's **Snapshots** note to match, and commit.

## ABI gate across the 1.0 release candidates

The gate (`tools/api-compat.py`, spec 2.3) compares the dumps with `API_BASELINE_REF` in
`ci.yml` and lets planned breaks through `tools/api-compat-allow.txt`. Its lifecycle is
part of the release:

1. **Freeze (task 14), before `v1.0.0-rc.1`:** set `API_COMPAT_ENFORCE: "true"` in
   `ci.yml` (exactly `true` or `false`; anything else fails the step). The PR gate is now
   required. The rc.1 tag's publish gate runs against `v0.9.2` with the generated list.
2. **First PR after `v1.0.0-rc.1` is tagged:** move `API_BASELINE_REF` to `v1.0.0-rc.1`
   and empty the allow-list by regenerating it against the RC (no findings, so only the
   header is left, and the CI regeneration check uses the new baseline). From an rc baseline on, the script fails on any entry that is
   not `rc-soak`, in report mode too. (`orrery-widget` already publishes from rc.1 on:
   the release PR dropped its exclusion from `publish.yml`.)
3. **A break found during the soak:** Andrii approves it in a comment on #89. A PR makes
   the change, adds one row per removed dump line to `tools/api-ledger-map.tsv` with reason
   `rc-soak` and that comment's URL as the ledger field
   (`https://github.com/koza4e4ok/Orrery/issues/89#issuecomment-<id>`), and regenerates the
   allow-list from the map with the command in step 4 of the release flow (with the current
   `API_BASELINE_REF`), so the CI regeneration check stays green. Do not add `rc-soak` entries
   to the allow-list by hand: CI rejects an allow-list that differs from the generated one. The
   script checks the URL's shape on every baseline, Ritsuko checks it is Andrii's at review. Tag `rc.2`: its
   publish gate runs against `rc.1` and passes on those entries. The first PR after `rc.2`
   moves the baseline to `rc.2` and empties the list again.
4. **`v1.0.0`:** the list must be empty. `publish.yml` passes `--forbid-entries` for any
   final tag, and a `1.0.0`+ baseline takes no entries either. After the release, move
   `API_BASELINE_REF` to `v1.0.0`.
5. **1.1, `orrery-widget` graduates:** drop `--require-empty orrery-widget` from `ci.yml`
   and `publish.yml`; from then on its dumps are compared like any stable module.

## Ledger map after task 8: unmapped findings

`tools/api-ledger.py` generated `docs/api-audit-1.0.md` and `tools/api-ledger-map.tsv` at
`50bd6e3`. Once task 9 deletes the bridges it cannot find them any more, so it is not rerun;
from then on the map and the ledger are maintained by hand, and review is the guard (CI only
checks that the allow-list is what the committed map generates; `api-compat.py` checks each
map row's reason, that its ledger field is an existing row with the letter of its reason
(`1.0-bridge` B, `1.0-signature` S, `1.0-dataclass` D, `1.0-removal` X), and the soak link of `rc-soak`
rows).

When a PR regenerates the allow-list and an entry comes out as `TODO-reason | TODO-ledger-row`
(the parser then fails with exit 2), the finding is not in the ledger. If the break is
intended:

1. Add a ledger row to `docs/api-audit-1.0.md` in the right section, with the next free ID
   (`B-046`, `S-003`, `D-046`, ...). Never renumber or reuse an existing ID.
2. Add one map row per removed dump line (module, class, reason, the new ID, the exact dump
   line from the baseline dump) to `tools/api-ledger-map.tsv`.
3. Regenerate the allow-list and commit all three files in the same PR. Ritsuko reviews the
   new rows.

If the break is not intended, fix the code instead. Task 10 in particular: a hand-written
`copy` must keep every parameter's default value. Without the defaults the
`copy$default` synthetic line disappears, which is a source break for every caller that
names only some arguments; that line is not in the map (the D rows only cover `componentN`),
so it shows up as `TODO`. Keep the defaults rather than adding a row for it.

## Local dry-run (no credentials needed)

```bash
./gradlew publishToMavenLocal
ls ~/.m2/repository/me/kozakov/orrery/
```

Signing is skipped locally: the publish convention only calls `signAllPublications()`
when the `signingInMemoryKey` Gradle property is present.

## One version for all modules

Every `orrery-*` artifact is released from the same `VERSION_NAME`. `orrery-widget`
(experimental) uses `@InternalOrreryApi` declarations of `orrery-compose`, so it pins
that exact version: `strictly` in its Gradle module metadata and `[X.Y.Z]` for the
`me.kozakov.orrery` dependencies in its POM. Check both after a dry run:

```bash
./gradlew :orrery-widget:publishToMavenLocal
cat ~/.m2/repository/me/kozakov/orrery/orrery-widget/X.Y.Z/orrery-widget-X.Y.Z.module | grep -B2 -A6 strictly
grep -A3 '<artifactId>orrery-compose' ~/.m2/repository/me/kozakov/orrery/orrery-widget-android/X.Y.Z/*.pom
```

Gradle consumers fail fast on a mismatched `orrery-compose` version; for Maven the
`[X.Y.Z]` pin is best effort, because nearest-wins mediation lets a version the app
declares itself override it.

`@ExperimentalOrreryApi` and `@InternalOrreryApi` declarations are left out of the ABI
dumps (`abiValidation` filters in the build-logic conventions), so `orrery-widget`'s
committed dumps stay empty until it graduates; list its changes under an
"Experimental" heading in `CHANGELOG.md`.
