#!/usr/bin/env python3
"""Regression harness for LocalArknights game endpoints.

Checks:
  1. runtime/analysis/pendientes-38.7.61.txt must be empty (or every listed
     route is reported: HTTP status + whether the response is the empty-delta
     fallback).
  2. With --smoke, hits a representative set of implemented routes (one or
     more per block) and fails if any returns result!=0 or the empty-delta
     fallback.

Usage:
  ARK_SECRET=... python3 scripts/ark-endpoints-check.py [--smoke]
      [--base-url http://127.0.0.1:18741] [--uid 10000004]

The secret can also be passed with --secret. No credentials are stored here.
"""
import argparse
import json
import os
import sys
import urllib.error
import urllib.request

SMOKE = [
    # G-02
    ("/quest/unlockHideStage", {"stageId": "act19side_tr01"}),
    ("/activity/year5General/getInfReward", {"activityId": "act1mainss", "rewardCount": 1}),
    # G-03
    ("/activity/arkhub/syncInfo", {}),
    # G-05 / G-06
    ("/activity/autochessSeason/setChessPoolDeploy", {"activityId": "act3autochess", "chessPool": {"chess_1": {}}}),
    ("/activity/multiplayerV3/changeTitle", {"activityId": "act2multi", "select": ["title_1"]}),
    # G-07
    ("/activity/vecBreakV2/changeBuffList", {"activityId": "act3break", "buffList": ["buff_1"]}),
    ("/activity/roguelike/createGame", {"activityId": "act12d6", "mode": "normal"}),
    ("/activity/enemyDuel/createTeam", {"activityId": "act3enemyduel", "modeId": "m1"}),
    # G-08
    ("/activity/bossRush/battleFinish", {"activityId": "act6bossrush"}),
    ("/activity/interlock/milestone", {"activityId": "act1lock", "mid": "m1"}),
    # G-09
    ("/deepSea/place", {"groupId": "g1", "placeId": "p1_1"}),
    ("/explore/confirmMission", {"id": "mission_1"}),
    ("/siracusaMap/operaCommentLike", {"groupId": "g1", "operaId": "opera_1", "commentId": "c_smoke"}),
    # G-10
    ("/activity/act35side/create", {"activityId": "act35side", "challengeId": "ch1"}),
    ("/activity/act38side/getInfo", {"activityId": "act38side"}),
    ("/activity/act42d0/battleFinish", {"actId": "act42d0"}),
    ("/activity/act44side/startGame", {"activityId": "act44side"}),
    # G-11
    ("/activity/act13side/clearFlag", {"activityId": "act13side", "flag": "agenda"}),
    ("/activity/act27side/nextDay", {"activityId": "act27side"}),
    ("/activity/typeAct3d0/selectFaction", {"activityId": "act3d0", "faction": "f1"}),
    ("/aprilFool/act3fun/battleStart", {"stageId": "s1"}),
    ("/trainingGround/battleStart", {"stageId": "ch_1"}),
]


def post(base_url, path, body, secret, uid):
    req = urllib.request.Request(
        base_url.rstrip("/") + path,
        data=json.dumps(body).encode(),
        method="POST",
        headers={
            "Host": "gs.arknights.global",
            "secret": secret,
            "uid": str(uid),
            "Content-Type": "application/json",
        },
    )
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")
    except Exception as e:
        return 0, str(e)


def is_empty_fallback(text):
    try:
        d = json.loads(text)
    except Exception:
        return False
    pdd = d.get("playerDataDelta")
    if not isinstance(pdd, dict):
        return False
    mod = pdd.get("modified")
    deleted = pdd.get("deleted")
    extra = [k for k in d.keys() if k not in ("result", "playerDataDelta", "battleId")]
    return isinstance(mod, dict) and not mod and isinstance(deleted, dict) and not deleted and "battleId" not in d and not extra


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base-url", default="http://127.0.0.1:18741")
    ap.add_argument("--pending", default="runtime/analysis/pendientes-38.7.61.txt")
    ap.add_argument("--bodies", help="optional JSON map path -> body for pending routes")
    ap.add_argument("--secret", default=os.environ.get("ARK_SECRET", ""))
    ap.add_argument("--uid", default=os.environ.get("ARK_UID", "10000004"))
    ap.add_argument("--smoke", action="store_true")
    args = ap.parse_args()

    failures = 0
    pending = []
    if os.path.exists(args.pending):
        with open(args.pending, encoding="utf-8") as f:
            pending = [ln.strip() for ln in f if ln.strip()]
    else:
        print(f"WARN: pending file not found: {args.pending}")

    print(f"pending routes: {len(pending)}")
    if pending:
        failures += len(pending)
        bodies = {}
        if args.bodies and os.path.exists(args.bodies):
            bodies = json.load(open(args.bodies, encoding="utf-8"))
        for path in pending:
            if args.secret:
                status, text = post(args.base_url, path, bodies.get(path, {}), args.secret, args.uid)
                empty = is_empty_fallback(text)
                print(f"FAIL pending {path}: http={status} empty_fallback={empty}")
            else:
                print(f"FAIL pending {path} (no secret; static check only)")

    if args.smoke:
        if not args.secret:
            print("ERROR: --smoke needs --secret or ARK_SECRET")
            return 2
        ok = 0
        for path, body in SMOKE:
            status, text = post(args.base_url, path, body, args.secret, args.uid)
            try:
                d = json.loads(text)
                result = d.get("result", 0 if "battleId" in d else None)
            except Exception:
                result = None
            bad = status != 200 or result != 0 or is_empty_fallback(text)
            print(f"{'FAIL' if bad else 'ok  '} smoke {path} http={status} result={result}")
            if bad:
                failures += 1
                print("     " + text[:200].replace("\n", " "))
            else:
                ok += 1
        print(f"smoke: {ok}/{len(SMOKE)} ok")

    if failures:
        print(f"RESULT: FAIL ({failures} problem(s))")
        return 1
    print("RESULT: OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
