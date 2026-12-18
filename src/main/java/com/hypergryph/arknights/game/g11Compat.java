package com.hypergryph.arknights.game;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.hypergryph.arknights.ArknightsApplication;
import com.hypergryph.arknights.core.dao.userDao;
import com.hypergryph.arknights.core.pojo.Account;
import java.util.List;
import java.util.UUID;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * G-11: historias clásicas, abril y restos (69 rutas).
 */
@RestController
public class g11Compat {

    private static JSONObject emptyDelta() {
        JSONObject pdd = new JSONObject(true);
        pdd.put("modified", new JSONObject(true));
        pdd.put("deleted", new JSONObject(true));
        return pdd;
    }

    private static JSONObject okResponse(JSONObject modified) {
        JSONObject pdd = new JSONObject(true);
        pdd.put("modified", modified == null ? new JSONObject(true) : modified);
        pdd.put("deleted", new JSONObject(true));
        JSONObject out = new JSONObject(true);
        out.put("result", 0);
        out.put("playerDataDelta", pdd);
        return out;
    }

    private static JSONObject errorOf(String message) {
        JSONObject bad = new JSONObject(true);
        bad.put("result", 1);
        bad.put("error", message);
        bad.put("playerDataDelta", emptyDelta());
        return bad;
    }

    private static Account accountOf(String secret, HttpServletResponse response) {
        if (secret == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return null;
        }
        List<Account> accounts = userDao.queryAccountBySecret(secret);
        if (accounts == null || accounts.size() != 1) {
            return null;
        }
        if (accounts.get(0).getBan() == 1L) {
            response.setStatus(500);
            return null;
        }
        return accounts.get(0);
    }

    private static Account reload(Long uid) {
        List<Account> l = userDao.queryAccountByUid(uid);
        return l == null || l.isEmpty() ? null : l.get(0);
    }

    private static JSONObject ensureObject(JSONObject parent, String key) {
        JSONObject o = parent.getJSONObject(key);
        if (o == null) {
            o = new JSONObject(true);
            parent.put(key, o);
        }
        return o;
    }

    private static JSONArray ensureArray(JSONObject parent, String key) {
        JSONArray a = parent.getJSONArray(key);
        if (a == null) {
            a = new JSONArray();
            parent.put(key, a);
        }
        return a;
    }

    private static String actOf(JSONObject body, String def) {
        String a = body == null ? null : body.getString("activityId");
        if (a == null || a.isEmpty()) {
            a = body == null ? null : body.getString("actId");
        }
        return a == null || a.isEmpty() ? def : a;
    }

    private static JSONObject stateOf(JSONObject userData, String type, String act, String kind) {
        JSONObject activityRoot = ensureObject(userData, "activity");
        JSONObject map = ensureObject(activityRoot, type);
        JSONObject state = map.getJSONObject(act);
        if (state == null) {
            state = new JSONObject(true);
            if ("ACT13".equals(kind)) {
                state.put("token", 0);
                state.put("favorList", new JSONArray());
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("got", new JSONArray());
                state.put("milestone", mil);
                state.put("agenda", 0);
                JSONObject flag = new JSONObject(true);
                flag.put("agenda", false);
                flag.put("mission", false);
                state.put("flag", flag);
                JSONObject mission = new JSONObject(true);
                mission.put("random", 0);
                mission.put("condition", new JSONObject(true));
                mission.put("pool", new JSONArray());
                mission.put("board", new JSONArray());
                state.put("mission", mission);
            } else if ("ACT27".equals(kind)) {
                state.put("day", 1);
                state.put("signedIn", false);
                state.put("stock", new JSONObject(true));
                state.put("state", 0);
                state.put("sale", new JSONObject(true));
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("got", new JSONArray());
                state.put("milestone", mil);
                state.put("favorList", new JSONArray());
                state.put("coin", 0);
                state.put("campaignCnt", 0);
            } else if ("ACT20".equals(kind)) {
                JSONObject base = new JSONObject(true);
                base.put("actCoin", 0);
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("claimedCount", 0);
                base.put("milestone", mil);
                state.put("actBase", base);
                state.put("dailyJudgeTimes", 0);
                state.put("entertainmentCompetition", new JSONObject(true));
                JSONObject hot = new JSONObject(true);
                hot.put("hotVal", 0);
                hot.put("dailyHotVal", 0);
                state.put("hotValue", hot);
                state.put("hasJoinedExhibition", false);
                state.put("campaignCnt", 0);
                state.put("favorList", new JSONArray());
            } else if ("ACT24".equals(kind)) {
                JSONObject meal = new JSONObject(true);
                meal.put("chance", 0);
                meal.put("id", "");
                meal.put("digested", false);
                state.put("meal", meal);
                JSONObject alch = new JSONObject(true);
                alch.put("price", 0);
                alch.put("item", new JSONObject(true));
                alch.put("gacha", new JSONObject(true));
                state.put("alchemy", alch);
                state.put("tool", new JSONObject(true));
                state.put("favorList", new JSONArray());
                JSONObject hunt = new JSONObject(true);
                hunt.put("infoBook", new JSONObject(true));
                hunt.put("enemyKillCntStats", new JSONObject(true));
                hunt.put("collectRewards", 0);
                state.put("hunt", hunt);
                state.put("unlockItemMap", new JSONObject(true));
                state.put("globalBan", false);
            } else if ("ACT25".equals(kind)) {
                state.put("investigativeToken", 0);
                state.put("actCoin", 0);
                state.put("dailyTokenRefresh", false);
                state.put("areas", new JSONObject(true));
                state.put("favorList", new JSONArray());
                JSONObject inc = new JSONObject(true);
                inc.put("harvenessTimeline", new JSONArray());
                inc.put("additionalHarvest", 0);
                inc.put("currentRate", 0);
                inc.put("preparedRate", 0);
                inc.put("lastHarvenessTs", 0L);
                state.put("incremenalGame", inc);
                state.put("tokenRecvCnt", 0);
                state.put("buff", new JSONArray());
            } else if ("ACT29".equals(kind)) {
                state.put("actCoin", 0);
                state.put("accessToken", 0);
                state.put("favorList", new JSONArray());
                state.put("rareMelodyMade", false);
                JSONObject major = new JSONObject(true);
                major.put("isOpen", false);
                major.put("npc", new JSONObject(true));
                state.put("majorNPC", major);
                JSONObject hidden = new JSONObject(true);
                hidden.put("needShow", false);
                hidden.put("npc", new JSONObject(true));
                state.put("hiddenNPC", hidden);
                JSONObject daily = new JSONObject(true);
                daily.put("slot", new JSONObject(true));
                state.put("dailyNPC", daily);
                state.put("fragmentBag", new JSONObject(true));
                state.put("melodyBag", new JSONObject(true));
                state.put("melodyNax", new JSONObject(true));
                state.put("majorFinDic", new JSONObject(true));
            } else if ("ACT3D0".equals(kind)) {
                state.put("faction", "");
                state.put("gachaCoin", 0);
                state.put("ticket", 0);
                state.put("clue", new JSONObject(true));
                state.put("box", new JSONObject(true));
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("rewards", new JSONObject(true));
                state.put("milestone", mil);
                state.put("favorList", new JSONArray());
            } else if ("ACT4D0".equals(kind)) {
                state.put("story", new JSONObject(true));
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("rewards", new JSONObject(true));
                state.put("milestone", mil);
            } else if ("ACT5D1".equals(kind)) {
                state.put("coin", 0);
                state.put("pt", 0);
                JSONObject shop = new JSONObject(true);
                shop.put("count", 0);
                shop.put("order", 0);
                state.put("shop", shop);
                state.put("runeStage", new JSONObject(true));
                state.put("stageEnemy", new JSONObject(true));
            }
            map.put(act, state);
        }
        return state;
    }

    private static JSONObject stateDelta(String type, String act, JSONObject stateDelta) {
        JSONObject map = new JSONObject(true);
        map.put(act, stateDelta);
        JSONObject activityDelta = new JSONObject(true);
        activityDelta.put(type, map);
        JSONObject modified = new JSONObject(true);
        modified.put("activity", activityDelta);
        return modified;
    }

    private static JSONObject rootDelta(String key, JSONObject value) {
        JSONObject modified = new JSONObject(true);
        modified.put(key, value);
        return modified;
    }

    private static JSONObject startBattleResponse(JSONObject modified) {
        JSONObject pdd = new JSONObject(true);
        pdd.put("modified", modified == null ? new JSONObject(true) : modified);
        pdd.put("deleted", new JSONObject(true));
        JSONObject out = new JSONObject(true);
        out.put("battleId", UUID.randomUUID().toString());
        out.put("isApProtect", false);
        out.put("apFailReturn", 0);
        out.put("notifyPowerScoreNotEnoughIfFailed", false);
        out.put("inApProtectPeriod", false);
        out.put("playerDataDelta", pdd);
        return out;
    }

    // ------------------------------------------------------------------ act13side

    @PostMapping(value = {"/activity/act13side/clearFlag"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a13ClearFlag(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
       ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act13side/clearFlag");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String flag = body == null ? null : body.getString("flag");
        if (flag == null || flag.isEmpty()) {
            return errorOf("flag 不能为空");
        }
        final String act = actOf(body, "act13side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT13SIDE", act, "ACT13");
            JSONObject flags = ensureObject(state, "flag");
            flags.put(flag, false);
            userDao.setUserData(uid, userData);
            JSONObject fDelta = new JSONObject(true);
            fDelta.put(flag, false);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("flag", fDelta);
            return okResponse(stateDelta("TYPE_ACT13SIDE", act, stDelta));
        }
    }

    private JSONObject a13MissionOp(String secret, JSONObject body, HttpServletRequest request,
                                    HttpServletResponse response, String path) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act13side/" + path);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act13side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT13SIDE", act, "ACT13");
            JSONObject mission = ensureObject(state, "mission");
            JSONArray pool = ensureArray(mission, "pool");
            JSONArray board = ensureArray(mission, "board");
            if ("dailyMissionRandom".equals(path)) {
                mission.put("random", mission.getIntValue("random") + 1);
            } else if ("dailyMissionAccept".equals(path)) {
                int idx = body == null ? -1 : body.getIntValue("poolIdx");
                JSONObject data = (idx >= 0 && idx < pool.size()) ? pool.getJSONObject(idx) : null;
                JSONObject wp = new JSONObject(true);
                wp.put("mission", data == null ? new JSONObject(true) : data);
                JSONObject prog = new JSONObject(true);
                prog.put("target", 0);
                prog.put("value", 0);
                wp.put("progress", prog);
                board.add(wp);
            } else if ("dailyMissionCancel".equals(path)) {
                int idx = body == null ? -1 : body.getIntValue("boardIdx");
                if (idx >= 0 && idx < board.size()) {
                    board.remove(idx);
                }
            } else if ("dailyMissionCommit".equals(path)) {
                int idx = body == null ? -1 : body.getIntValue("boardIdx");
                if (idx >= 0 && idx < board.size()) {
                    JSONObject wp = board.getJSONObject(idx);
                    JSONObject prog = ensureObject(wp, "progress");
                    prog.put("value", prog.getIntValue("target"));
                }
            } else if ("dailyMissionReplace".equals(path)) {
                int idx = body == null ? -1 : body.getIntValue("poolIdx");
                JSONObject data = (idx >= 0 && idx < pool.size()) ? pool.getJSONObject(idx) : null;
                JSONArray idxs = body == null ? null : body.getJSONArray("boardIdxs");
                if (idxs != null) {
                    for (int i = 0; i < idxs.size(); i++) {
                        int bIdx = idxs.getIntValue(i);
                        if (bIdx >= 0 && bIdx < board.size()) {
                            JSONObject wp = new JSONObject(true);
                            wp.put("mission", data == null ? new JSONObject(true) : data);
                            JSONObject prog = new JSONObject(true);
                            prog.put("target", 0);
                            prog.put("value", 0);
                            wp.put("progress", prog);
                            board.set(bIdx, wp);
                        }
                    }
                }
                mission.put("random", mission.getIntValue("random") + 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("mission", mission);
            return okResponse(stateDelta("TYPE_ACT13SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act13side/dailyMissionAccept"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a13Accept(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        return a13MissionOp(secret, body, request, response, "dailyMissionAccept");
    }

    @PostMapping(value = {"/activity/act13side/dailyMissionCancel"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a13Cancel(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        return a13MissionOp(secret, body, request, response, "dailyMissionCancel");
    }

    @PostMapping(value = {"/activity/act13side/dailyMissionCommit"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a13Commit(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        return a13MissionOp(secret, body, request, response, "dailyMissionCommit");
    }

    @PostMapping(value = {"/activity/act13side/dailyMissionRandom"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a13Random(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        return a13MissionOp(secret, body, request, response, "dailyMissionRandom");
    }

    @PostMapping(value = {"/activity/act13side/dailyMissionReplace"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a13Replace(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        return a13MissionOp(secret, body, request, response, "dailyMissionReplace");
    }

    @PostMapping(value = {"/activity/act13side/longMissionCommit"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a13LongCommit(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act13side/longMissionCommit");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String missionId = body == null ? "" : body.getString("missionId");
        final String act = actOf(body, "act13side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT13SIDE", act, "ACT13");
            JSONObject mil = ensureObject(state, "milestone");
            JSONArray got = ensureArray(mil, "got");
            if (missionId != null && !missionId.isEmpty() && !got.contains(missionId)) {
                got.add(missionId);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", mil);
            return okResponse(stateDelta("TYPE_ACT13SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act13side/longMissionCommitBatch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a13LongBatch(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act13side/longMissionCommitBatch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String groupId = body == null ? "" : body.getString("groupId");
        final String act = actOf(body, "act13side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT13SIDE", act, "ACT13");
            JSONObject mil = ensureObject(state, "milestone");
            JSONArray got = ensureArray(mil, "got");
            if (groupId != null && !groupId.isEmpty() && !got.contains(groupId)) {
                got.add(groupId);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", mil);
            return okResponse(stateDelta("TYPE_ACT13SIDE", act, stDelta));
        }
    }

    // ------------------------------------------------------------------ act27side

    @PostMapping(value = {"/activity/act27side/nextDay"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a27NextDay(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act27side/nextDay");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act27side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT27SIDE", act, "ACT27");
            state.put("day", state.getIntValue("day") + 1);
            state.put("signedIn", true);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("day", state.getIntValue("day"));
            stDelta.put("signedIn", true);
            return okResponse(stateDelta("TYPE_ACT27SIDE", act, stDelta));
        }
    }

    private JSONObject a27SaleOp(String secret, JSONObject body, HttpServletRequest request,
                                 HttpServletResponse response, String path) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act27side/" + path);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act27side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT27SIDE", act, "ACT27");
            JSONObject sale = ensureObject(state, "sale");
            JSONObject stDelta = new JSONObject(true);
            if ("saleStart".equals(path)) {
                state.put("state", 1);
                if (!sale.containsKey("stateSell")) {
                    sale.put("stateSell", 1);
                    sale.put("inquire", new JSONObject(true));
                    sale.put("groupId", "");
                    sale.put("buyers", new JSONObject(true));
                    sale.put("purchasesTmp", new JSONObject(true));
                    sale.put("purchases", new JSONObject(true));
                    sale.put("sellsTmp", new JSONObject(true));
                    sale.put("sells", new JSONObject(true));
                }
                stDelta.put("state", 1);
                stDelta.put("sale", sale);
            } else if ("saleSettle".equals(path)) {
                state.put("state", 0);
                sale.put("stateSell", 0);
                JSONObject mil = ensureObject(state, "milestone");
                mil.put("point", mil.getIntValue("point") + 1);
                stDelta.put("state", 0);
                stDelta.put("milestone", mil);
                stDelta.put("sale", sale);
            } else if ("sell".equals(path)) {
                String dayKey = String.valueOf(state.getIntValue("day"));
                JSONObject sells = ensureObject(sale, "sells");
                JSONObject today = ensureObject(sells, dayKey);
                JSONObject info = new JSONObject(true);
                info.put("price", body == null ? 0 : body.getIntValue("price"));
                info.put("count", 1);
                info.put("bonus", 0);
                today.put(dayKey + "_" + System.currentTimeMillis(), info);
                stDelta.put("sale", sale);
            } else if ("purchase".equals(path)) {
                String dayKey = String.valueOf(state.getIntValue("day"));
                JSONObject purchases = ensureObject(sale, "purchases");
                JSONObject today = ensureObject(purchases, dayKey);
                JSONObject info = new JSONObject(true);
                info.put("strategy", 0);
                info.put("count", 1);
                today.put(dayKey + "_" + System.currentTimeMillis(), info);
                stDelta.put("sale", sale);
            } else if ("inquirePurchase".equals(path) || "inquireSell".equals(path)) {
                stDelta.put("sale", sale);
            }
            userDao.setUserData(uid, userData);
            return okResponse(stateDelta("TYPE_ACT27SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act27side/saleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a27SaleStart(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        return a27SaleOp(secret, body, request, response, "saleStart");
    }

    @PostMapping(value = {"/activity/act27side/saleSettle"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a27SaleSettle(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        return a27SaleOp(secret, body, request, response, "saleSettle");
    }

    @PostMapping(value = {"/activity/act27side/sell"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a27Sell(@RequestHeader(value = "secret", required = false) String secret,
                              @RequestBody(required = false) JSONObject body,
                              HttpServletRequest request, HttpServletResponse response) {
        return a27SaleOp(secret, body, request, response, "sell");
    }

    @PostMapping(value = {"/activity/act27side/purchase"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a27Purchase(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        return a27SaleOp(secret, body, request, response, "purchase");
    }

    @PostMapping(value = {"/activity/act27side/inquireSell"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a27InquireSell(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        return a27SaleOp(secret, body, request, response, "inquireSell");
    }

    @PostMapping(value = {"/activity/act27side/inquirePurchase"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a27InquirePurchase(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        return a27SaleOp(secret, body, request, response, "inquirePurchase");
    }

    // ------------------------------------------------------- typeAct20side + retro

    @PostMapping(value = {"/activity/typeAct20side/competitionStart", "/retro/typeAct20side/competitionStart"},
            produces = {"application/json;charset=UTF-8"})
    public JSONObject a20CompStart(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        final boolean retro = request.getRequestURI() != null && request.getRequestURI().startsWith("/retro/");
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] "
                + (retro ? "/retro/typeAct20side/competitionStart" : "/activity/typeAct20side/competitionStart"));
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String act = actOf(body, retro ? "retro" : "act20side");
        if (retro && body != null && body.getString("retroId") != null) {
            act = body.getString("retroId");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "TYPE_ACT20SIDE", act, "ACT20");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/typeAct20side/competitionFinish", "/retro/typeAct20side/competitionFinish"},
            produces = {"application/json;charset=UTF-8"})
    public JSONObject a20CompFinish(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        final boolean retro = request.getRequestURI() != null && request.getRequestURI().startsWith("/retro/");
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] "
                + (retro ? "/retro/typeAct20side/competitionFinish" : "/activity/typeAct20side/competitionFinish"));
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String act = actOf(body, retro ? "retro" : "act20side");
        if (retro && body != null && body.getString("retroId") != null) {
            act = body.getString("retroId");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT20SIDE", act, "ACT20");
            JSONObject hot = ensureObject(state, "hotValue");
            hot.put("hotVal", hot.getIntValue("hotVal") + 1);
            JSONObject base = ensureObject(state, "actBase");
            JSONObject mil = ensureObject(base, "milestone");
            mil.put("point", mil.getIntValue("point") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("hotValue", hot);
            stDelta.put("actBase", base);
            JSONObject out = okResponse(stateDelta("TYPE_ACT20SIDE", act, stDelta));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/typeAct20side/judge"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a20Judge(@RequestHeader(value = "secret", required = false) String secret,
                               @RequestBody(required = false) JSONObject body,
                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct20side/judge");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act20side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT20SIDE", act, "ACT20");
            state.put("dailyJudgeTimes", state.getIntValue("dailyJudgeTimes") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("dailyJudgeTimes", state.getIntValue("dailyJudgeTimes"));
            return okResponse(stateDelta("TYPE_ACT20SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/typeAct20side/pick"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a20Pick(@RequestHeader(value = "secret", required = false) String secret,
                              @RequestBody(required = false) JSONObject body,
                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct20side/pick");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act20side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT20SIDE", act, "ACT20");
            state.put("hasJoinedExhibition", true);
            JSONObject hot = ensureObject(state, "hotValue");
            hot.put("dailyHotVal", hot.getIntValue("dailyHotVal") + (body == null ? 0 : body.getIntValue("picked")));
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("hasJoinedExhibition", true);
            stDelta.put("hotValue", hot);
            return okResponse(stateDelta("TYPE_ACT20SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/typeAct20side/confirmExhiCar"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a20ConfirmExhiCar(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct20side/confirmExhiCar");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act20side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT20SIDE", act, "ACT20");
            state.put("hasJoinedExhibition", true);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("hasJoinedExhibition", true);
            return okResponse(stateDelta("TYPE_ACT20SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/typeAct20side/quickGetMilestoneAward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a20QuickMilestone(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct20side/quickGetMilestoneAward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act20side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT20SIDE", act, "ACT20");
            JSONObject base = ensureObject(state, "actBase");
            JSONObject mil = ensureObject(base, "milestone");
            mil.put("claimedCount", mil.getIntValue("point"));
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("actBase", base);
            return okResponse(stateDelta("TYPE_ACT20SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/typeAct20side/quickRecycle"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a20QuickRecycle(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct20side/quickRecycle");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act20side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT20SIDE", act, "ACT20");
            JSONObject base = ensureObject(state, "actBase");
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("actBase", base);
            return okResponse(stateDelta("TYPE_ACT20SIDE", act, stDelta));
        }
    }

    // ------------------------------------------------------------------ act24side

    @PostMapping(value = {"/activity/act24side/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a24BattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act24side/battleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act24side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "TYPE_ACT24SIDE", act, "ACT24");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/act24side/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a24BattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act24side/battleFinish");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act24side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT24SIDE", act, "ACT24");
            JSONObject hunt = ensureObject(state, "hunt");
            JSONObject kills = ensureObject(hunt, "enemyKillCntStats");
            kills.put("total", kills.getIntValue("total") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("hunt", hunt);
            JSONObject out = okResponse(stateDelta("TYPE_ACT24SIDE", act, stDelta));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/act24side/eat"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a24Eat(@RequestHeader(value = "secret", required = false) String secret,
                             @RequestBody(required = false) JSONObject body,
                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act24side/eat");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String meal = body == null ? "" : body.getString("meal");
        final String act = actOf(body, "act24side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT24SIDE", act, "ACT24");
            JSONObject m = ensureObject(state, "meal");
            m.put("id", meal == null ? "" : meal);
            m.put("digested", true);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("meal", m);
            return okResponse(stateDelta("TYPE_ACT24SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act24side/setTool"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a24SetTool(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act24side/setTool");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray tools = body == null ? null : body.getJSONArray("tools");
        if (tools == null) {
            return errorOf("tools 不能为空");
        }
        final String act = actOf(body, "act24side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT24SIDE", act, "ACT24");
            JSONObject tool = ensureObject(state, "tool");
            JSONObject delta = new JSONObject(true);
            for (int i = 0; i < tools.size(); i++) {
                String id = tools.getString(i);
                if (id != null && !id.isEmpty()) {
                    tool.put(id, 1);
                    delta.put(id, 1);
                }
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("tool", delta);
            return okResponse(stateDelta("TYPE_ACT24SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act24side/alchemy"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a24Alchemy(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act24side/alchemy");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String box = body == null ? "" : body.getString("gachaBox");
        JSONObject items = body == null ? null : body.getJSONObject("items");
        final String act = actOf(body, "act24side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT24SIDE", act, "ACT24");
            JSONObject alch = ensureObject(state, "alchemy");
            JSONObject gacha = ensureObject(alch, "gacha");
            JSONObject entry = new JSONObject(true);
            entry.put("box", box == null ? "" : box);
            entry.put("items", items == null ? new JSONObject(true) : items);
            gacha.put(box == null ? "" : box, entry);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("alchemy", alch);
            return okResponse(stateDelta("TYPE_ACT24SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act24side/getHuntCollectRewards"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a24HuntRewards(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act24side/getHuntCollectRewards");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act24side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT24SIDE", act, "ACT24");
            JSONObject hunt = ensureObject(state, "hunt");
            hunt.put("collectRewards", 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("hunt", hunt);
            return okResponse(stateDelta("TYPE_ACT24SIDE", act, stDelta));
        }
    }

    // ------------------------------------------------------------------ act25side

    @PostMapping(value = {"/act25side/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a25BattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act25side/battleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act25side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "TYPE_ACT25SIDE", act, "ACT25");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/act25side/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a25BattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act25side/battleFinish");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act25side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT25SIDE", act, "ACT25");
            state.put("actCoin", state.getIntValue("actCoin") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("actCoin", state.getIntValue("actCoin"));
            JSONObject out = okResponse(stateDelta("TYPE_ACT25SIDE", act, stDelta));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/act25side/dailyRefresh"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a25DailyRefresh(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act25side/dailyRefresh");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act25side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT25SIDE", act, "ACT25");
            state.put("dailyTokenRefresh", true);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("dailyTokenRefresh", true);
            return okResponse(stateDelta("TYPE_ACT25SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/act25side/harvest"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a25Harvest(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act25side/harvest");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act25side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT25SIDE", act, "ACT25");
            JSONObject inc = ensureObject(state, "incremenalGame");
            inc.put("lastHarvenessTs", System.currentTimeMillis() / 1000L);
            state.put("tokenRecvCnt", state.getIntValue("tokenRecvCnt") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("incremenalGame", inc);
            stDelta.put("tokenRecvCnt", state.getIntValue("tokenRecvCnt"));
            return okResponse(stateDelta("TYPE_ACT25SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/act25side/investigate"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a25Investigate(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act25side/investigate");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String areaId = body == null ? "" : body.getString("areaId");
        if (areaId == null || areaId.isEmpty()) {
            return errorOf("areaId 不能为空");
        }
        final String act = actOf(body, "act25side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT25SIDE", act, "ACT25");
            JSONObject areas = ensureObject(state, "areas");
            JSONObject area = ensureObject(areas, areaId);
            if (!area.containsKey("missions")) {
                area.put("missions", new JSONObject(true));
                area.put("missionId", "");
                area.put("lastFinMissionId", "");
            }
            if (area.getString("missionId") == null || area.getString("missionId").isEmpty()) {
                area.put("missionId", body == null ? "" : body.getString("missionId"));
            }
            if (area.getString("missionId") != null && !area.getString("missionId").isEmpty()) {
                JSONObject missions = ensureObject(area, "missions");
                JSONObject m = ensureObject(missions, area.getString("missionId"));
                m.put("state", 1);
                JSONObject prog = new JSONObject(true);
                prog.put("target", 0);
                prog.put("value", 0);
                m.put("progress", prog);
            }
            userDao.setUserData(uid, userData);
            JSONObject aDelta = new JSONObject(true);
            aDelta.put(areaId, area);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("areas", aDelta);
            return okResponse(stateDelta("TYPE_ACT25SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/act25side/finishInvestigation"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a25FinishInvestigation(@RequestHeader(value = "secret", required = false) String secret,
                                             @RequestBody(required = false) JSONObject body,
                                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act25side/finishInvestigation");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String areaId = body == null ? "" : body.getString("areaId");
        if (areaId == null || areaId.isEmpty()) {
            return errorOf("areaId 不能为空");
        }
        final String act = actOf(body, "act25side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT25SIDE", act, "ACT25");
            JSONObject areas = ensureObject(state, "areas");
            JSONObject area = ensureObject(areas, areaId);
            if (!area.containsKey("missions")) {
                area.put("missions", new JSONObject(true));
                area.put("missionId", "");
                area.put("lastFinMissionId", "");
            }
            String mid = area.getString("missionId");
            if (mid != null && !mid.isEmpty()) {
                JSONObject missions = ensureObject(area, "missions");
                JSONObject m = ensureObject(missions, mid);
                m.put("state", 2);
                area.put("lastFinMissionId", mid);
                area.put("missionId", "");
            }
            userDao.setUserData(uid, userData);
            JSONObject aDelta = new JSONObject(true);
            aDelta.put(areaId, area);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("areas", aDelta);
            return okResponse(stateDelta("TYPE_ACT25SIDE", act, stDelta));
        }
    }

    // ------------------------------------------------------------------ act29side

    @PostMapping(value = {"/act29side/commitMelody"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a29CommitMelody(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act29side/commitMelody");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String melodyId = body == null ? "" : body.getString("melodyId");
        final String act = actOf(body, "act29side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT29SIDE", act, "ACT29");
            JSONObject bag = ensureObject(state, "melodyBag");
            if (melodyId != null && !melodyId.isEmpty()) {
                bag.put(melodyId, bag.getIntValue(melodyId) + 1);
            }
            if (body != null && body.getString("npc") != null) {
                JSONObject daily = ensureObject(state, "dailyNPC");
                JSONObject slot = ensureObject(daily, "slot");
                JSONObject n = ensureObject(slot, body.getString("npc"));
                n.put("tryTimes", n.getIntValue("tryTimes") + 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("melodyBag", bag);
            return okResponse(stateDelta("TYPE_ACT29SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/act29side/startMajorInvest"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a29StartMajor(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act29side/startMajorInvest");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act29side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT29SIDE", act, "ACT29");
            JSONObject major = ensureObject(state, "majorNPC");
            major.put("isOpen", true);
            if (!major.containsKey("npc")) {
                major.put("npc", new JSONObject(true));
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("majorNPC", major);
            return okResponse(stateDelta("TYPE_ACT29SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/act29side/syncthesize"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a29Synthesize(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act29side/syncthesize");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String orcheId = body == null ? "" : body.getString("orcheId");
        JSONArray fragments = body == null ? null : body.getJSONArray("fragments");
        final String act = actOf(body, "act29side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT29SIDE", act, "ACT29");
            JSONObject fbag = ensureObject(state, "fragmentBag");
            if (fragments != null) {
                for (int i = 0; i < fragments.size(); i++) {
                    String id = fragments.getString(i);
                    if (id != null && !id.isEmpty()) {
                        fbag.put(id, Math.max(0, fbag.getIntValue(id) - 1));
                    }
                }
            }
            JSONObject mbag = ensureObject(state, "melodyBag");
            if (orcheId != null && !orcheId.isEmpty()) {
                mbag.put(orcheId, mbag.getIntValue(orcheId) + 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("fragmentBag", fbag);
            stDelta.put("melodyBag", mbag);
            return okResponse(stateDelta("TYPE_ACT29SIDE", act, stDelta));
        }
    }

    // ------------------------------------------------------------------ typeAct3d0

    @PostMapping(value = {"/activity/typeAct3d0/selectFaction"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a3d0Faction(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct3d0/selectFaction");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act3d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT3D0", act, "ACT3D0");
            state.put("faction", body == null ? "" : body.getString("faction"));
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("faction", state.getString("faction"));
            return okResponse(stateDelta("TYPE_ACT3D0", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/typeAct3d0/getGachaInfo"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a3d0GachaInfo(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct3d0/getGachaInfo");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act3d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "TYPE_ACT3D0", act, "ACT3D0");
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("info", new JSONObject(true));
            return out;
        }
    }

    @PostMapping(value = {"/activity/typeAct3d0/gacha"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a3d0Gacha(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct3d0/gacha");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int count = body == null ? 1 : body.getIntValue("count");
        final String act = actOf(body, "act3d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT3D0", act, "ACT3D0");
            JSONObject milestone = ensureObject(state, "milestone");
            milestone.put("point", milestone.getIntValue("point") + Math.max(0, count));
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", milestone);
            JSONObject out = okResponse(stateDelta("TYPE_ACT3D0", act, stDelta));
            out.put("items", new JSONArray());
            out.put("unlock", new JSONArray());
            out.put("clues", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/typeAct3d0/getMilestoneReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a3d0Milestone(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct3d0/getMilestoneReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String rewardId = body == null ? "" : body.getString("rewardId");
        final String act = actOf(body, "act3d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT3D0", act, "ACT3D0");
            JSONObject milestone = ensureObject(state, "milestone");
            JSONObject rewards = ensureObject(milestone, "rewards");
            if (rewardId != null && !rewardId.isEmpty()) {
                rewards.put(rewardId, 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", milestone);
            return okResponse(stateDelta("TYPE_ACT3D0", act, stDelta));
        }
    }

    // ------------------------------------------------------------------ typeAct4d0

    @PostMapping(value = {"/activity/typeAct4d0/finishStory"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a4d0FinishStory(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct4d0/finishStory");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String storyId = body == null ? "" : body.getString("storyId");
        final String act = actOf(body, "act4d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT4D0", act, "ACT4D0");
            JSONObject story = ensureObject(state, "story");
            if (storyId != null && !storyId.isEmpty()) {
                story.put(storyId, 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("story", story);
            return okResponse(stateDelta("TYPE_ACT4D0", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/typeAct4d0/getReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a4d0GetReward(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct4d0/getReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String rewardId = body == null ? "" : body.getString("rewardId");
        final String act = actOf(body, "act4d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT4D0", act, "ACT4D0");
            JSONObject milestone = ensureObject(state, "milestone");
            JSONObject rewards = ensureObject(milestone, "rewards");
            if (rewardId != null && !rewardId.isEmpty()) {
                rewards.put(rewardId, 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", milestone);
            return okResponse(stateDelta("TYPE_ACT4D0", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/typeAct4d0/unlockStory"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a4d0UnlockStory(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct4d0/unlockStory");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String rewardId = body == null ? "" : body.getString("rewardId");
        final String act = actOf(body, "act4d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT4D0", act, "ACT4D0");
            JSONObject story = ensureObject(state, "story");
            if (rewardId != null && !rewardId.isEmpty()) {
                story.put(rewardId, 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("story", story);
            return okResponse(stateDelta("TYPE_ACT4D0", act, stDelta));
        }
    }

    // ------------------------------------------------------------------ typeAct5d1

    @PostMapping(value = {"/activity/typeAct5d1/getInfo"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a5d1GetInfo(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct5d1/getInfo");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act5d1");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT5D1", act, "ACT5D1");
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("actData", state);
            return out;
        }
    }

    @PostMapping(value = {"/activity/typeAct5d1/getGoodsList"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a5d1GoodsList(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct5d1/getGoodsList");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act5d1");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "TYPE_ACT5D1", act, "ACT5D1");
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("goodList", new JSONArray());
            out.put("progressGoodList", new JSONObject(true));
            return out;
        }
    }

    @PostMapping(value = {"/activity/typeAct5d1/buyGoods"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a5d1BuyGoods(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct5d1/buyGoods");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int count = body == null ? 1 : body.getIntValue("count");
        final String act = actOf(body, "act5d1");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT5D1", act, "ACT5D1");
            JSONObject shop = ensureObject(state, "shop");
            shop.put("count", shop.getIntValue("count") + Math.max(1, count));
            shop.put("order", shop.getIntValue("order") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("shop", shop);
            return okResponse(stateDelta("TYPE_ACT5D1", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/typeAct5d1/buyRune"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject a5d1BuyRune(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct5d1/buyRune");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? "" : body.getString("stageId");
        String runeId = body == null ? "" : body.getString("runeId");
        if (stageId == null || stageId.isEmpty()) {
            return errorOf("stageId 不能为空");
        }
        final String act = actOf(body, "act5d1");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT5D1", act, "ACT5D1");
            JSONObject stages = ensureObject(state, "runeStage");
            JSONObject st = ensureObject(stages, stageId);
            if (!st.containsKey("rune")) {
                st.put("schedule", "");
                st.put("available", 0);
                st.put("scores", 0);
                st.put("rune", new JSONObject(true));
            }
            JSONObject runes = ensureObject(st, "rune");
            if (runeId != null && !runeId.isEmpty()) {
                runes.put(runeId, 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject sDelta = new JSONObject(true);
            sDelta.put(stageId, st);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("runeStage", sDelta);
            return okResponse(stateDelta("TYPE_ACT5D1", act, stDelta));
        }
    }

    // ---------------------------------------------------------------- aprilFool

    private static JSONObject aprilDelta(String fun, JSONObject funDelta) {
        JSONObject af = new JSONObject(true);
        af.put(fun, funDelta);
        JSONObject modified = new JSONObject(true);
        modified.put("aprilFool", af);
        return modified;
    }

    private static JSONObject funStageStart(JSONObject state, JSONObject body) {
        JSONObject stages = ensureObject(state, "stages");
        String stageId = body == null ? "" : body.getString("stageId");
        JSONObject entry = stages.getJSONObject(stageId);
        if (entry == null) {
            entry = new JSONObject(true);
            entry.put("rts", System.currentTimeMillis() / 1000L);
            entry.put("state", 1);
            stages.put(stageId, entry);
        }
        return stages;
    }

    private JSONObject funBattleStart(String secret, JSONObject body, HttpServletRequest request,
                                      HttpServletResponse response, String fun) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /aprilFool/" + fun + "/battleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject af = ensureObject(userData, "aprilFool");
            JSONObject state = ensureObject(af, fun);
            JSONObject stages = funStageStart(state, body);
            userDao.setUserData(uid, userData);
            JSONObject funDelta = new JSONObject(true);
            funDelta.put("stages", stages);
            return startBattleResponse(aprilDelta(fun, funDelta));
        }
    }

    private JSONObject funBattleFinish(String secret, JSONObject body, HttpServletRequest request,
                                       HttpServletResponse response, String fun) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /aprilFool/" + fun + "/battleFinish");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject af = ensureObject(userData, "aprilFool");
            JSONObject state = ensureObject(af, fun);
            JSONObject stages = ensureObject(state, "stages");
            for (String k : stages.keySet()) {
                JSONObject st = stages.getJSONObject(k);
                if (st != null && st.getIntValue("state") == 1) {
                    st.put("state", 2);
                    break;
                }
            }
            userDao.setUserData(uid, userData);
            JSONObject funDelta = new JSONObject(true);
            funDelta.put("stages", stages);
            JSONObject out = okResponse(aprilDelta(fun, funDelta));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/aprilFool/act3fun/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af3Start(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleStart(secret, body, request, response, "act3fun");
    }
    @PostMapping(value = {"/aprilFool/act3fun/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af3Finish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleFinish(secret, body, request, response, "act3fun");
    }
    @PostMapping(value = {"/aprilFool/act4fun/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af4Start(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleStart(secret, body, request, response, "act4fun");
    }
    @PostMapping(value = {"/aprilFool/act4fun/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af4Finish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleFinish(secret, body, request, response, "act4fun");
    }
    @PostMapping(value = {"/aprilFool/act5fun/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af5Start(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleStart(secret, body, request, response, "act5fun");
    }
    @PostMapping(value = {"/aprilFool/act5fun/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af5Finish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleFinish(secret, body, request, response, "act5fun");
    }
    @PostMapping(value = {"/aprilFool/act6fun/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af6Start(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleStart(secret, body, request, response, "act6fun");
    }
    @PostMapping(value = {"/aprilFool/act6fun/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af6Finish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleFinish(secret, body, request, response, "act6fun");
    }
    @PostMapping(value = {"/aprilFool/act7fun/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af7Start(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleStart(secret, body, request, response, "act7fun");
    }
    @PostMapping(value = {"/aprilFool/act7fun/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af7Finish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return funBattleFinish(secret, body, request, response, "act7fun");
    }
    @PostMapping(value = {"/aprilFool/act6fun/recvReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject af6Recv(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /aprilFool/act6fun/recvReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String rewardId = body == null ? "" : body.getString("rewardId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject af = ensureObject(userData, "aprilFool");
            JSONObject state = ensureObject(af, "act6fun");
            JSONArray recv = ensureArray(state, "recvList");
            if (rewardId != null && !rewardId.isEmpty() && !recv.contains(rewardId)) {
                recv.add(rewardId);
            }
            userDao.setUserData(uid, userData);
            JSONObject funDelta = new JSONObject(true);
            funDelta.put("recvList", recv);
            return okResponse(aprilDelta("act6fun", funDelta));
        }
    }

    // ---------------------------------------------- arcade / football / rune / training

    @PostMapping(value = {"/activity/arcade/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arcadeStart(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return genericBattleStart(secret, body, request, response, "/activity/arcade/battleStart", "ARCADE", "ACT1ARCADE");
    }
    @PostMapping(value = {"/activity/arcade/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arcadeFinish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return genericBattleFinish(secret, body, request, response, "/activity/arcade/battleFinish", "ARCADE", "ACT1ARCADE");
    }
    @PostMapping(value = {"/activity/football/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject footballStart(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return genericBattleStart(secret, body, request, response, "/activity/football/battleStart", "ACT_FOOTBALL", "ACT1FOOTBALL");
    }
    @PostMapping(value = {"/activity/football/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject footballFinish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        return genericBattleFinish(secret, body, request, response, "/activity/football/battleFinish", "ACT_FOOTBALL", "ACT1FOOTBALL");
    }

    private JSONObject genericBattleStart(String secret, JSONObject body, HttpServletRequest request, HttpServletResponse response,
                                          String logPath, String type, String defaultAct) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] " + logPath);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, defaultAct);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject activityRoot = ensureObject(userData, "activity");
            JSONObject map = ensureObject(activityRoot, type);
            JSONObject state = map.getJSONObject(act);
            if (state == null) {
                state = new JSONObject(true);
                state.put("point", 0);
                state.put("got", new JSONArray());
                map.put(act, state);
            }
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    private JSONObject genericBattleFinish(String secret, JSONObject body, HttpServletRequest request, HttpServletResponse response,
                                           String logPath, String type, String defaultAct) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] " + logPath);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, defaultAct);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject activityRoot = ensureObject(userData, "activity");
            JSONObject map = ensureObject(activityRoot, type);
            JSONObject state = map.getJSONObject(act);
            if (state == null) {
                state = new JSONObject(true);
                state.put("point", 0);
                state.put("got", new JSONArray());
                map.put(act, state);
            }
            state.put("point", state.getIntValue("point") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("point", state.getIntValue("point"));
            JSONObject out = okResponse(stateDelta(type, act, stDelta));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/rune/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject runeStart(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /rune/battleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureObject(userData, "recalRune");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/rune/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject runeFinish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /rune/battleFinish");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? null : body.getString("stageId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject rune = ensureObject(userData, "recalRune");
            JSONObject seasons = ensureObject(rune, "seasons");
            JSONObject delta = new JSONObject(true);
            if (stageId != null && !stageId.isEmpty()) {
                // mark the stage in every season's stage map where it exists
                for (String sk : seasons.keySet()) {
                    JSONObject season = seasons.getJSONObject(sk);
                    JSONObject stages = season == null ? null : season.getJSONObject("stage");
                    JSONObject st = stages == null ? null : stages.getJSONObject(stageId);
                    if (st != null) {
                        st.put("state", 2);
                    }
                }
                delta.put("seasons", seasons);
            }
            userDao.setUserData(uid, userData);
            JSONObject modified = rootDelta("recalRune", delta);
            JSONObject out = okResponse(modified);
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/trainingGround/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject tgStart(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /trainingGround/battleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? "" : body.getString("stageId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject tg = ensureObject(userData, "trainingGround");
            JSONObject stages = ensureObject(tg, "stages");
            JSONObject entry = ensureObject(stages, stageId == null ? "" : stageId);
            entry.put("stageId", stageId == null ? "" : stageId);
            entry.put("state", 1);
            entry.put("rts", System.currentTimeMillis() / 1000L);
            userDao.setUserData(uid, userData);
            return startBattleResponse(rootDelta("trainingGround", tg));
        }
    }

    @PostMapping(value = {"/trainingGround/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject tgFinish(@RequestHeader(value = "secret", required = false) String secret, @RequestBody(required = false) JSONObject body, HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /trainingGround/battleFinish");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject tg = ensureObject(userData, "trainingGround");
            JSONObject stages = ensureObject(tg, "stages");
            for (String k : stages.keySet()) {
                JSONObject st = stages.getJSONObject(k);
                if (st != null && st.getIntValue("state") == 1) {
                    st.put("state", 2);
                    break;
                }
            }
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(rootDelta("trainingGround", tg));
            out.put("rewards", new JSONArray());
            return out;
        }
    }
}
