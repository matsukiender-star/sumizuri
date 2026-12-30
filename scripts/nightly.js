// The nightly debug builds, kept on the releases of their own repo so the release app never sees them.
const fs = require("fs");
const { compareVersions, notesSince, upload } = require("./release-assets.js");

const nightlyRepo = { owner: "Sumizuri", repo: "nightly" };
// How many nightlies stay, so a tester can go back a few days, and how many tests of pull requests.
const keep = 5;
const keepTests = 3;
const builtFrom = /Built from \S+@([0-9a-f]{40})/;

// The nightlies that are out, the newest first. A test of pull requests that are not merged is marked as a test version, and only counts when asked for.
async function nightlies(github, tests) {
  const releases = await github.paginate(github.rest.repos.listReleases, { ...nightlyRepo, per_page: 100 });
  const shown = releases.filter((release) => !release.draft && release.prerelease === tests);
  return shown.sort((a, b) => compareVersions(b.tag_name, a.tag_name));
}

// The commit the newest nightly was built from, or null when there is none.
async function lastCommit(github) {
  const match = (await nightlies(github, false))[0]?.body?.match(builtFrom);
  return match ? match[1] : null;
}

// The newest release that is shown to everyone, or 0.0.0 when there is none.
async function newestRelease(github, owner, repo) {
  const releases = await github.paginate(github.rest.repos.listReleases, { owner, repo, per_page: 100 });
  const shown = releases.filter((release) => !release.draft && !release.prerelease).map((release) => release.tag_name);
  return shown.sort(compareVersions).at(-1) || "0.0.0";
}

// The pull requests still open, leaving out drafts, Dependabot updates and the one just merged, which can show as open for a moment.
async function openPulls(github, owner, repo, merged) {
  const just = /^Merge pull request #(\d+)/.exec(merged || "")?.[1];
  const pulls = await github.paginate(github.rest.pulls.list, { owner, repo, state: "open", per_page: 100 });
  return pulls.filter((pull) => !pull.draft && pull.user?.login !== "dependabot[bot]" && String(pull.number) !== just);
}

// The pull requests a run by hand asks for, such as 221 or "221, 230", each held at the commit it is on now, so what is pushed to it after that is not built.
async function askedPulls(github, owner, repo, text) {
  const numbers = [...new Set((text || "").split(/[\s,#]+/).filter(Boolean))];
  const wrong = numbers.find((number) => !/^\d+$/.test(number));
  if (wrong) throw new Error(`${wrong} is not the number of a pull request`);
  const pulls = [];
  for (const number of numbers) {
    const { data } = await github.rest.pulls.get({ owner, repo, pull_number: Number(number) });
    if (data.merged) throw new Error(`Pull request ${number} is merged already, so every nightly has it`);
    if (data.state !== "open") throw new Error(`Pull request ${number} is closed`);
    pulls.push({ number: data.number, title: data.title, sha: data.head.sha });
  }
  return pulls;
}

// Decides whether to build and with which version. A nightly is the next version after the newest release, such as 0.5.7-nightly.42, so it always counts as newer than that release, and the number of the run keeps nightlies in order. A test of pull requests ends in their numbers, such as 0.5.7-nightly.42.pr221, and the nightly after it is newer again.
async function pick({ github, core, owner, repo, sha, run, force, merged, asked }) {
  const pulls = await askedPulls(github, owner, repo, asked);
  const last = await lastCommit(github);
  if (last === sha && !force) {
    core.info(`Main is still at ${sha.slice(0, 7)}, the commit of the last nightly, so there is nothing to build`);
    return { build: false };
  }
  // A row of merges makes one nightly, built once the last open pull request is in. A run by hand builds anyway, to test while pull requests are open.
  if (!force) {
    const open = await openPulls(github, owner, repo, merged);
    if (open.length > 0) {
      core.info(`Waiting for ${open.length} open pull requests first: ${open.map((pull) => "#" + pull.number).join(", ")}`);
      return { build: false };
    }
  }
  const newest = await newestRelease(github, owner, repo);
  const [major, minor, patch] = newest.split("-")[0].split(".").map((part) => parseInt(part, 10) || 0);
  const next = `${major}.${minor}.${patch + 1}`;
  const test = pulls.length > 0 ? `.pr${pulls.map((pull) => pull.number).join("-")}` : "";
  const version = `${next}-nightly.${run}${test}`;
  // Android only installs a build over one with a lower number, and the release apps stay far below this one.
  const code = 1000000000 + run;
  core.info(`Building ${version} from ${sha.slice(0, 7)}, the last nightly was from ${last ? last.slice(0, 7) : "nothing"}`);
  return {
    build: true,
    version,
    code,
    last,
    // An iPhone shows only numbers as a version, and a store needs each nightly to have its own.
    phone: `${next}.${run}`,
    pulls: JSON.stringify(pulls),
    // The same pull requests for the script that merges them.
    merge: pulls.map((pull) => `${pull.number}:${pull.sha}`).join(" "),
  };
}

// The page of a nightly: what it is, what changed and what it was built from.
async function pageOf({ github, owner, repo, sha, last, pulls, iphone }) {
  const phone = iphone ? "The iPhone file comes about an hour after the others, as a Mac takes long to build it." : "";
  if (pulls.length > 0) {
    return [
      "A test of pull requests that are not merged yet, on top of main. Nobody gets it as an update. It installs over the nightly, and the next nightly installs over it.",
      "What it saves may not work in a later nightly, so make a backup first.",
      `## In this test\n\n${pulls.map((pull) => `- ${pull.title} (${owner}/${repo}#${pull.number}, at ${pull.sha.slice(0, 7)})`).join("\n")}`,
      phone,
      `On top of ${owner}/${repo}@${sha}`,
    ].filter(Boolean).join("\n\n");
  }
  // The changes since the last nightly, or for the first one since the newest release.
  const since = last || (await newestRelease(github, owner, repo));
  const heading = last ? "Since the last nightly" : `Since ${since}`;
  let changes = "";
  try {
    changes = since === "0.0.0" ? "" : notesSince(since);
  } catch {
    changes = "";
  }
  return [
    "A debug build of main, made after pull requests are merged and none are left open. It installs as its own app beside the release one and updates only from here.",
    changes ? `## ${heading}\n\n${changes.replace(/^## /gm, "### ")}` : "",
    phone,
    `Built from ${owner}/${repo}@${sha}`,
  ].filter(Boolean).join("\n\n");
}

// Puts the files on a new release of the nightly repo, shown once they are all on it, and removes the oldest ones past the few that stay. A test of pull requests is marked as a test version, so no app updates to it by itself. Gives the id of the release, for the iPhone file that comes later.
async function publish({ github, core, version, ...built }) {
  const test = built.pulls.length > 0;
  const body = await pageOf({ github, ...built });
  const all = await github.paginate(github.rest.repos.listReleases, { ...nightlyRepo, per_page: 100 });
  // A run that failed half way left its draft, which is used again.
  const id = all.find((release) => release.tag_name === version)?.id ?? (await github.rest.repos.createRelease({
    ...nightlyRepo,
    tag_name: version,
    name: test ? `Test of ${built.pulls.map((pull) => pull.number).join(", ")} ${version}` : `Nightly ${version}`,
    body,
    draft: true,
    prerelease: test,
  })).data.id;
  await upload({ github, ...nightlyRepo, id, prefix: "Sumizuri-" });
  const shown = await github.rest.repos.updateRelease({ ...nightlyRepo, release_id: id, draft: false, make_latest: test ? "false" : "true" });
  core.info(`${version} is on ${shown.data.html_url}`);
  for (const release of (await nightlies(github, test)).slice(test ? keepTests : keep)) {
    await github.rest.repos.deleteRelease({ ...nightlyRepo, release_id: release.id });
    await github.rest.git.deleteRef({ ...nightlyRepo, ref: `tags/${release.tag_name}` }).catch(() => {});
    core.info(`Removed the old nightly ${release.tag_name}`);
  }
  return id;
}

// Puts the iPhone file on the nightly that is already out. The source the stores read is kept in the nightly repo and not on the release, so its link works while a Mac still builds the next one.
async function addPhone({ github, core, id, version, source }) {
  await upload({ github, ...nightlyRepo, id, prefix: "Sumizuri-ios" });
  if (!source) return;
  const file = { ...nightlyRepo, path: "altstore.json" };
  const old = await github.rest.repos.getContent(file).then((found) => found.data.sha, (error) => {
    if (error.status === 404) return undefined;
    throw error;
  });
  await github.rest.repos.createOrUpdateFileContents({
    ...file,
    sha: old,
    message: `The iPhone app of ${version}`,
    content: fs.readFileSync(source).toString("base64"),
  });
  core.info(`The stores now see ${version}`);
}

module.exports = { pick, publish, addPhone };
