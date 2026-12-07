// Promotes a release that is already on Google Play from one track to a higher one, without
// re-uploading. Used by .github/workflows/promote.yml; can also run locally with --dry-run.
//
// Env:
//   PLAY_SERVICE_ACCOUNT_JSON  service-account key JSON (Play Console API access)
//   PACKAGE_NAME               e.g. com.thirtydayreset.app
//   FROM_TRACK, TO_TRACK       internal | alpha (closed testing) | beta (open testing) | production,
//                              or a custom closed-track name
//   VERSION_CODE               optional; default = the highest version code on FROM_TRACK
//   USER_FRACTION              optional, production staged rollout, e.g. 0.2 (default: full rollout)
//   DRY_RUN=1                  print the plan, don't commit the edit
import { androidpublisher, auth } from '@googleapis/androidpublisher';

const RANK = { internal: 0, alpha: 1, beta: 2, production: 3 };
const rank = (t) => RANK[t] ?? 1; // custom tracks are closed-testing tracks

function env(name, required = true) {
  const v = process.env[name]?.trim();
  if (required && !v) throw new Error(`missing env ${name}`);
  return v || undefined;
}

async function main() {
  const packageName = env('PACKAGE_NAME');
  const from = env('FROM_TRACK');
  const to = env('TO_TRACK');
  const wantedCode = env('VERSION_CODE', false);
  const fraction = env('USER_FRACTION', false);
  const dryRun = process.env.DRY_RUN === '1';

  if (rank(to) <= rank(from)) throw new Error(`can only promote upward (${from} -> ${to})`);
  if (fraction !== undefined) {
    const f = Number(fraction);
    if (!(f > 0 && f <= 1)) throw new Error(`USER_FRACTION must be in (0, 1], was ${fraction}`);
    if (to !== 'production' && f < 1) throw new Error('staged rollout only applies to production');
  }

  const credentials = JSON.parse(env('PLAY_SERVICE_ACCOUNT_JSON'));
  const client = await new auth.GoogleAuth({
    credentials,
    scopes: ['https://www.googleapis.com/auth/androidpublisher'],
  }).getClient();
  const play = androidpublisher({ version: 'v3', auth: client });

  const edit = (await play.edits.insert({ packageName })).data;
  try {
    const source = (await play.edits.tracks.get({ packageName, editId: edit.id, track: from })).data;
    const releases = (source.releases ?? []).filter((r) => r.versionCodes?.length);
    if (!releases.length) throw new Error(`no releases on track ${from}`);
    const release = wantedCode
      ? releases.find((r) => r.versionCodes.includes(String(wantedCode)))
      : releases.sort((a, b) => Math.max(...b.versionCodes.map(Number)) - Math.max(...a.versionCodes.map(Number)))[0];
    if (!release) throw new Error(`version code ${wantedCode} not found on ${from}`);

    const staged = fraction !== undefined && Number(fraction) < 1;
    const target = {
      name: release.name,
      versionCodes: release.versionCodes,
      releaseNotes: release.releaseNotes,
      status: staged ? 'inProgress' : 'completed',
      ...(staged ? { userFraction: Number(fraction) } : {}),
    };
    console.log(`Promote ${packageName} ${release.versionCodes.join(',')} (${release.name}) ${from} -> ${to}` +
      (staged ? ` at ${Math.round(Number(fraction) * 100)}%` : ' (full rollout)'));

    if (dryRun) {
      console.log('DRY_RUN=1: not committing.');
      await play.edits.delete({ packageName, editId: edit.id });
      return;
    }
    await play.edits.tracks.update({
      packageName, editId: edit.id, track: to, requestBody: { track: to, releases: [target] },
    });
    await play.edits.commit({ packageName, editId: edit.id });
    console.log('Committed. Production and closed-track changes still go through Play review.');
  } catch (e) {
    await play.edits.delete({ packageName, editId: edit.id }).catch(() => {});
    throw e;
  }
}

main().catch((e) => {
  console.error(`promote failed: ${e.message}`);
  process.exit(1);
});
