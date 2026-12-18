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
 * G-10: historias recientes — act35side (9), act42d0 (5), act46side (5),
 * act42side (4), act44side (4), act38side (3), act45side (2), act36side (1).
 */
@RestController
public class g10Compat {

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
            if ("ACT35".equals(kind)) {
                state.put("carving", new JSONObject(true));
                state.put("unlock", new JSONObject(true));
                state.put("record", new JSONObject(true));
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("got", new JSONArray());
                state.put("milestone", mil);
                state.put("coin", 0);
                state.put("campaignCnt", 0);
                state.put("favorList", new JSONArray());
            } else if ("ACT38".equals(kind)) {
                state.put("coin", 0);
                state.put("favorList", new JSONArray());
                state.put("fireworkPuzzleDict", new JSONObject(true));
            } else if ("ACT42D0".equals(kind)) {
                state.put("milestone", 0);
                state.put("areas", new JSONObject(true));
                state.put("spStages", new JSONObject(true));
                state.put("milestoneRecv", new JSONArray());
                state.put("theHardestStage", "");
            } else if ("ACT42".equals(kind)) {
                state.put("coin", 0);
                state.put("favorList", new JSONArray());
                state.put("outerPlayerOpen", false);
                state.put("taskMap", new JSONObject(true));
                state.put("gunMap", new JSONObject(true));
                state.put("fileMap", new JSONObject(true));
                JSONObject ti = new JSONObject(true);
                ti.put("has", 0);
                ti.put("got", 0);
                ti.put("dailyState", 0);
                state.put("trustedItem", ti);
                state.put("dailyRewardState", 1);
            } else if ("ACT44".equals(kind)) {
                state.put("coin", 0);
                state.put("favorList", new JSONArray());
                state.put("campaignCnt", 0);
                state.put("informantPt", 0);
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("got", new JSONArray());
                state.put("milestone", mil);
                state.put("businessDay", 1);
                state.put("unlockedCustomers", new JSONObject(true));
                state.put("unlockedTags", new JSONObject(true));
                state.put("isNew", true);
                state.put("outerOpen", false);
                state.put("informant", new JSONObject(true));
            } else if ("ACT45".equals(kind)) {
                state.put("coin", 0);
                state.put("favorList", new JSONArray());
                state.put("platformUnlock", false);
                state.put("charState", new JSONObject(true));
                state.put("mailState", new JSONObject(true));
            } else if ("ACT46".equals(kind)) {
                state.put("coin", 0);
                state.put("favorList", new JSONArray());
                state.put("outerOpen", false);
                state.put("game", new JSONObject(true));
                state.put("monoStages", new JSONObject(true));
            } else if ("ACT36".equals(kind)) {
                JSONObject fh = new JSONObject(true);
                fh.put("enemySlot", new JSONObject(true));
                fh.put("food", new JSONObject(true));
                fh.put("rewardState", 0);
                state.put("foodHandbookInfo", fh);
                state.put("coin", 0);
                state.put("favorList", new JSONArray());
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

    // ============================================================== act35side
    // (Carving: TYPE_ACT35SIDE.act35side)

    private static JSONObject carvingOf(JSONObject state) {
        JSONObject c = ensureObject(state, "carving");
        if (!c.containsKey("state")) {
            c.put("id", "");
            c.put("round", 1);
            c.put("score", 0);
            c.put("state", 0);
            c.put("roundCoinAdd", 0);
            c.put("material", new JSONObject(true));
            c.put("card", new JSONObject(true));
            c.put("slotCnt", 0);
            c.put("shop", new JSONObject(true));
            c.put("mission", new JSONObject(true));
        }
        return c;
    }

    @PostMapping(value = {"/activity/act35side/create"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35Create(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act35side/create");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String challengeId = body == null ? "" : body.getString("challengeId");
        final String act = actOf(body, "act35side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT35SIDE", act, "ACT35");
            JSONObject c = new JSONObject(true);
            c.put("id", challengeId == null ? "" : challengeId);
            c.put("round", 1);
            c.put("score", 0);
            c.put("state", 1);
            c.put("roundCoinAdd", 0);
            c.put("material", new JSONObject(true));
            c.put("card", new JSONObject(true));
            c.put("slotCnt", 0);
            c.put("shop", new JSONObject(true));
            c.put("mission", new JSONObject(true));
            state.put("carving", c);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("carving", c);
            return okResponse(stateDelta("TYPE_ACT35SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act35side/toBuy"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35ToBuy(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        return ac35SetState(secret, body, request, response, "toBuy", 1);
    }

    @PostMapping(value = {"/activity/act35side/toProcess"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35ToProcess(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        return ac35SetState(secret, body, request, response, "toProcess", 2);
    }

    private JSONObject ac35SetState(String secret, JSONObject body, HttpServletRequest request,
                                    HttpServletResponse response, String path, int st) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act35side/" + path);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act35side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT35SIDE", act, "ACT35");
            JSONObject c = carvingOf(state);
            c.put("state", st);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("carving", c);
            return okResponse(stateDelta("TYPE_ACT35SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act35side/refreshShop"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35RefreshShop(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act35side/refreshShop");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act35side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT35SIDE", act, "ACT35");
            JSONObject c = carvingOf(state);
            c.put("state", 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("carving", c);
            return okResponse(stateDelta("TYPE_ACT35SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act35side/buyCard"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35BuyCard(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act35side/buyCard");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int slot = body == null ? 0 : body.getIntValue("slot");
        final String act = actOf(body, "act35side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT35SIDE", act, "ACT35");
            JSONObject c = carvingOf(state);
            JSONObject cards = ensureObject(c, "card");
            String key = "slot_" + slot;
            cards.put(key, cards.getIntValue(key) + 1);
            c.put("slotCnt", c.getIntValue("slotCnt") + 1);
            c.put("state", 2);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("carving", c);
            return okResponse(stateDelta("TYPE_ACT35SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act35side/buySlot"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35BuySlot(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act35side/buySlot");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act35side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT35SIDE", act, "ACT35");
            JSONObject c = carvingOf(state);
            c.put("slotCnt", c.getIntValue("slotCnt") + 1);
            c.put("state", 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("carving", c);
            return okResponse(stateDelta("TYPE_ACT35SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act35side/process"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35Process(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act35side/process");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray cards = body == null ? null : body.getJSONArray("cards");
        final String act = actOf(body, "act35side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT35SIDE", act, "ACT35");
            JSONObject c = carvingOf(state);
            JSONObject cardMap = ensureObject(c, "card");
            if (cards != null) {
                for (int i = 0; i < cards.size(); i++) {
                    String id = cards.getString(i);
                    if (id != null && !id.isEmpty()) {
                        cardMap.put(id, Math.max(0, cardMap.getIntValue(id) - 1));
                    }
                }
            }
            c.put("state", 3);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("carving", c);
            return okResponse(stateDelta("TYPE_ACT35SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act35side/nextRound"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35NextRound(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act35side/nextRound");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act35side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT35SIDE", act, "ACT35");
            JSONObject c = carvingOf(state);
            c.put("round", c.getIntValue("round") + 1);
            c.put("state", 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("carving", c);
            return okResponse(stateDelta("TYPE_ACT35SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act35side/settle"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac35Settle(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act35side/settle");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act35side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT35SIDE", act, "ACT35");
            JSONObject c = carvingOf(state);
            c.put("state", 4);
            JSONObject record = ensureObject(state, "record");
            String id = c.getString("id");
            if (id != null && !id.isEmpty()) {
                int score = c.getIntValue("score");
                if (score > record.getIntValue(id)) {
                    record.put(id, score);
                }
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("carving", c);
            stDelta.put("record", record);
            return okResponse(stateDelta("TYPE_ACT35SIDE", act, stDelta));
        }
    }

    // ============================================================== act38side

    @PostMapping(value = {"/activity/act38side/getInfo"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac38GetInfo(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act38side/getInfo");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act38side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT38SIDE", act, "ACT38");
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("fireworkPuzzleDict", ensureObject(state, "fireworkPuzzleDict"));
            return okResponse(stateDelta("TYPE_ACT38SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act38side/completePuzzle"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac38Complete(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act38side/completePuzzle");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String puzzleId = body == null ? null : body.getString("puzzleId");
        if (puzzleId == null || puzzleId.isEmpty()) {
            return errorOf("puzzleId 不能为空");
        }
        JSONArray solution = body == null ? new JSONArray() : body.getJSONArray("solutionList");
        final String act = actOf(body, "act38side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT38SIDE", act, "ACT38");
            JSONObject dict = ensureObject(state, "fireworkPuzzleDict");
            JSONObject p = new JSONObject(true);
            p.put("puzzleStatus", 2);
            p.put("solutionList", solution == null ? new JSONArray() : solution);
            dict.put(puzzleId, p);
            userDao.setUserData(uid, userData);
            JSONObject dDelta = new JSONObject(true);
            dDelta.put(puzzleId, p);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("fireworkPuzzleDict", dDelta);
            return okResponse(stateDelta("TYPE_ACT38SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act38side/useHint"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac38UseHint(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act38side/useHint");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String puzzleId = body == null ? null : body.getString("puzzleId");
        if (puzzleId == null || puzzleId.isEmpty()) {
            return errorOf("puzzleId 不能为空");
        }
        JSONArray solution = body == null ? new JSONArray() : body.getJSONArray("solutionList");
        final String act = actOf(body, "act38side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT38SIDE", act, "ACT38");
            JSONObject dict = ensureObject(state, "fireworkPuzzleDict");
            JSONObject p = dict.getJSONObject(puzzleId);
            if (p == null) {
                p = new JSONObject(true);
                p.put("puzzleStatus", 1);
                dict.put(puzzleId, p);
            }
            p.put("solutionList", solution == null ? new JSONArray() : solution);
            userDao.setUserData(uid, userData);
            JSONObject dDelta = new JSONObject(true);
            dDelta.put(puzzleId, p);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("fireworkPuzzleDict", dDelta);
            return okResponse(stateDelta("TYPE_ACT38SIDE", act, stDelta));
        }
    }

    // ================================================================ act42d0

    @PostMapping(value = {"/activity/act42d0/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42d0BattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        return ac42d0Start(secret, body, request, response, "battleStart");
    }

    @PostMapping(value = {"/activity/act42d0/challengeStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42d0ChallengeStart(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        return ac42d0Start(secret, body, request, response, "challengeStart");
    }

    private JSONObject ac42d0Start(String secret, JSONObject body, HttpServletRequest request,
                                   HttpServletResponse response, String path) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act42d0/" + path);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act42d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "TYPE_ACT42D0", act, "ACT42D0");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/act42d0/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42d0BattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        return ac42d0Finish(secret, body, request, response, "battleFinish", 1);
    }

    @PostMapping(value = {"/activity/act42d0/challengeFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42d0ChallengeFinish(@RequestHeader(value = "secret", required = false) String secret,
                                            @RequestBody(required = false) JSONObject body,
                                            HttpServletRequest request, HttpServletResponse response) {
        return ac42d0Finish(secret, body, request, response, "challengeFinish", 2);
    }

    private JSONObject ac42d0Finish(String secret, JSONObject body, HttpServletRequest request,
                                    HttpServletResponse response, String path, int add) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act42d0/" + path);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act42d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT42D0", act, "ACT42D0");
            state.put("milestone", state.getIntValue("milestone") + add);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", state.getIntValue("milestone"));
            JSONObject out = okResponse(stateDelta("TYPE_ACT42D0", act, stDelta));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/act42d0/recvMilestone"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42d0RecvMilestone(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act42d0/recvMilestone");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray milestones = body == null ? null : body.getJSONArray("milestones");
        if (milestones == null) {
            return errorOf("milestones 不能为空");
        }
        final String act = actOf(body, "act42d0");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT42D0", act, "ACT42D0");
            JSONArray recv = ensureArray(state, "milestoneRecv");
            for (int i = 0; i < milestones.size(); i++) {
                String id = milestones.getString(i);
                if (id != null && !recv.contains(id)) {
                    recv.add(id);
                }
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestoneRecv", recv);
            return okResponse(stateDelta("TYPE_ACT42D0", act, stDelta));
        }
    }

    // ================================================================ act42side

    @PostMapping(value = {"/activity/act42side/acceptTask"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42AcceptTask(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        return ac42Task(secret, body, request, response, "acceptTask", 2);
    }

    @PostMapping(value = {"/activity/act42side/confirmTask"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42ConfirmTask(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        return ac42Task(secret, body, request, response, "confirmTask", 4);
    }

    private JSONObject ac42Task(String secret, JSONObject body, HttpServletRequest request,
                                HttpServletResponse response, String path, int st) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act42side/" + path);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String taskId = body == null ? null : body.getString("taskId");
        if (taskId == null || taskId.isEmpty()) {
            return errorOf("taskId 不能为空");
        }
        final String act = actOf(body, "act42side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT42SIDE", act, "ACT42");
            JSONObject tasks = ensureObject(state, "taskMap");
            JSONObject t = ensureObject(tasks, taskId);
            t.put("state", st);
            userDao.setUserData(uid, userData);
            JSONObject tDelta = new JSONObject(true);
            tDelta.put(taskId, t);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("taskMap", tDelta);
            return okResponse(stateDelta("TYPE_ACT42SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act42side/getDailyRewards"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42DailyRewards(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act42side/getDailyRewards");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act42side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT42SIDE", act, "ACT42");
            state.put("dailyRewardState", 0);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("dailyRewardState", 0);
            return okResponse(stateDelta("TYPE_ACT42SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act42side/getDailyTrustedItem"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac42TrustedItem(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act42side/getDailyTrustedItem");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act42side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT42SIDE", act, "ACT42");
            JSONObject ti = ensureObject(state, "trustedItem");
            ti.put("dailyState", 1);
            ti.put("got", ti.getIntValue("got") + 1);
            ti.put("has", ti.getIntValue("has") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("trustedItem", ti);
            return okResponse(stateDelta("TYPE_ACT42SIDE", act, stDelta));
        }
    }

    // ================================================================ act44side

    private static JSONObject informantOf(JSONObject state) {
        JSONObject inf = ensureObject(state, "informant");
        if (!inf.containsKey("state")) {
            inf.put("state", 0);
            inf.put("customerList", new JSONArray());
            inf.put("curCustomer", 0);
            inf.put("newsId", "");
            inf.put("customerId", "");
            inf.put("round", 1);
            inf.put("basicIncome", 0);
            inf.put("tag", "");
            inf.put("customerDialog", "");
            inf.put("keeperDialog", "");
            inf.put("insightTimes", 0);
            inf.put("boom", false);
            inf.put("insight", new JSONObject(true));
            inf.put("tradeInfo", new JSONObject(true));
            inf.put("settle", new JSONArray());
        }
        return inf;
    }

    @PostMapping(value = {"/activity/act44side/startGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac44Start(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act44side/startGame");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act44side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT44SIDE", act, "ACT44");
            JSONObject inf = new JSONObject(true);
            inf.put("state", 1);
            inf.put("customerList", new JSONArray());
            inf.put("curCustomer", 0);
            inf.put("newsId", "");
            inf.put("customerId", "");
            inf.put("round", 1);
            inf.put("basicIncome", 0);
            inf.put("tag", "");
            inf.put("customerDialog", "");
            inf.put("keeperDialog", "");
            inf.put("insightTimes", 0);
            inf.put("boom", false);
            inf.put("insight", new JSONObject(true));
            inf.put("tradeInfo", new JSONObject(true));
            inf.put("settle", new JSONArray());
            state.put("informant", inf);
            state.put("outerOpen", true);
            state.put("isNew", false);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("informant", inf);
            stDelta.put("outerOpen", true);
            return okResponse(stateDelta("TYPE_ACT44SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act44side/nextState"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac44NextState(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act44side/nextState");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act44side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT44SIDE", act, "ACT44");
            JSONObject inf = informantOf(state);
            int st = inf.getIntValue("state");
            inf.put("state", Math.min(5, st + 1));
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("informant", inf);
            return okResponse(stateDelta("TYPE_ACT44SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act44side/selectChoice"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac44SelectChoice(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act44side/selectChoice");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int index = body == null ? 0 : body.getIntValue("index");
        final String act = actOf(body, "act44side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT44SIDE", act, "ACT44");
            JSONObject inf = informantOf(state);
            inf.put("curCustomer", index);
            inf.put("state", 2);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("informant", inf);
            return okResponse(stateDelta("TYPE_ACT44SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act44side/useInsight"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac44UseInsight(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act44side/useInsight");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act44side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT44SIDE", act, "ACT44");
            JSONObject inf = informantOf(state);
            inf.put("insightTimes", inf.getIntValue("insightTimes") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("informant", inf);
            return okResponse(stateDelta("TYPE_ACT44SIDE", act, stDelta));
        }
    }

    // ================================================================ act45side

    @PostMapping(value = {"/activity/act45side/confirmChar"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac45ConfirmChar(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        return ac45Confirm(secret, body, request, response, "confirmChar", "charState");
    }

    @PostMapping(value = {"/activity/act45side/confirmMail"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac45ConfirmMail(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        return ac45Confirm(secret, body, request, response, "confirmMail", "mailState");
    }

    private JSONObject ac45Confirm(String secret, JSONObject body, HttpServletRequest request,
                                   HttpServletResponse response, String path, String key) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act45side/" + path);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act45side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT45SIDE", act, "ACT45");
            JSONObject map = ensureObject(state, key);
            JSONObject delta = new JSONObject(true);
            for (String k : map.keySet()) {
                JSONObject entry = map.getJSONObject(k);
                if (entry == null) {
                    entry = new JSONObject(true);
                    map.put(k, entry);
                }
                entry.put("state", 2);
                delta.put(k, entry);
            }
            state.put("platformUnlock", true);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put(key, delta);
            stDelta.put("platformUnlock", true);
            return okResponse(stateDelta("TYPE_ACT45SIDE", act, stDelta));
        }
    }

    // ================================================================ act46side

    @PostMapping(value = {"/activity/act46side/startGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac46Start(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act46side/startGame");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? "" : body.getString("stageId");
        final String act = actOf(body, "act46side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT46SIDE", act, "ACT46");
            JSONObject g = new JSONObject(true);
            g.put("stageId", stageId == null ? "" : stageId);
            g.put("startTs", System.currentTimeMillis() / 1000L);
            g.put("buff", new JSONArray());
            g.put("turn", 1);
            g.put("cardList", new JSONArray());
            g.put("lastCard", 0);
            g.put("step", 0);
            g.put("nodeList", new JSONArray());
            g.put("task", new JSONObject(true));
            state.put("game", g);
            state.put("outerOpen", true);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("game", g);
            stDelta.put("outerOpen", true);
            return okResponse(stateDelta("TYPE_ACT46SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act46side/move"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac46Move(@RequestHeader(value = "secret", required = false) String secret,
                               @RequestBody(required = false) JSONObject body,
                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act46side/move");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int index = body == null ? 0 : body.getIntValue("index");
        final String act = actOf(body, "act46side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT46SIDE", act, "ACT46");
            JSONObject g = ensureObject(state, "game");
            if (!g.containsKey("stageId")) {
                g.put("stageId", "");
                g.put("startTs", System.currentTimeMillis() / 1000L);
                g.put("buff", new JSONArray());
                g.put("turn", 1);
                g.put("cardList", new JSONArray());
                g.put("lastCard", 0);
                g.put("step", 0);
                g.put("nodeList", new JSONArray());
                g.put("task", new JSONObject(true));
            }
            g.put("lastCard", index);
            g.put("step", g.getIntValue("step") + 1);
            JSONArray cards = ensureArray(g, "cardList");
            cards.add(index);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("game", g);
            return okResponse(stateDelta("TYPE_ACT46SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act46side/mining"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac46Mining(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act46side/mining");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int index = body == null ? 0 : body.getIntValue("index");
        final String act = actOf(body, "act46side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT46SIDE", act, "ACT46");
            JSONObject g = ensureObject(state, "game");
            if (!g.containsKey("stageId")) {
                g.put("stageId", "");
                g.put("startTs", System.currentTimeMillis() / 1000L);
                g.put("buff", new JSONArray());
                g.put("turn", 1);
                g.put("cardList", new JSONArray());
                g.put("lastCard", 0);
                g.put("step", 0);
                g.put("nodeList", new JSONArray());
                g.put("task", new JSONObject(true));
            }
            g.put("lastCard", index);
            g.put("step", g.getIntValue("step") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("game", g);
            return okResponse(stateDelta("TYPE_ACT46SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act46side/endRound"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac46EndRound(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act46side/endRound");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act46side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT46SIDE", act, "ACT46");
            JSONObject g = ensureObject(state, "game");
            if (!g.containsKey("stageId")) {
                g.put("stageId", "");
                g.put("startTs", System.currentTimeMillis() / 1000L);
                g.put("buff", new JSONArray());
                g.put("turn", 1);
                g.put("cardList", new JSONArray());
                g.put("lastCard", 0);
                g.put("step", 0);
                g.put("nodeList", new JSONArray());
                g.put("task", new JSONObject(true));
            }
            g.put("turn", g.getIntValue("turn") + 1);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("game", g);
            return okResponse(stateDelta("TYPE_ACT46SIDE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act46side/settleGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac46Settle(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act46side/settleGame");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act46side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT46SIDE", act, "ACT46");
            JSONObject g = state.getJSONObject("game");
            JSONObject stages = ensureObject(state, "monoStages");
            String stageId = g == null ? null : g.getString("stageId");
            JSONObject stDelta = new JSONObject(true);
            if (stageId != null && !stageId.isEmpty()) {
                JSONObject entry = ensureObject(stages, stageId);
                entry.put("state", 2);
                if (!entry.containsKey("highScore")) {
                    entry.put("highScore", 0);
                }
                JSONObject sDelta = new JSONObject(true);
                sDelta.put(stageId, entry);
                stDelta.put("monoStages", sDelta);
            }
            state.put("outerOpen", false);
            state.put("game", null);
            stDelta.put("outerOpen", false);
            userDao.setUserData(uid, userData);
            JSONObject modified = stateDelta("TYPE_ACT46SIDE", act, stDelta);
            modified.getJSONObject("activity").getJSONObject("TYPE_ACT46SIDE").getJSONObject(act).put("game", null);
            return okResponse(modified);
        }
    }

    // ================================================================ act36side

    @PostMapping(value = {"/act36side/confirmDexNavReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject ac36ConfirmDexNavReward(@RequestHeader(value = "secret", required = false) String secret,
                                              @RequestBody(required = false) JSONObject body,
                                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /act36side/confirmDexNavReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act36side");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "TYPE_ACT36SIDE", act, "ACT36");
            JSONObject fh = ensureObject(state, "foodHandbookInfo");
            fh.put("rewardState", 2);
            userDao.setUserData(uid, userData);
            JSONObject fhDelta = new JSONObject(true);
            fhDelta.put("rewardState", 2);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("foodHandbookInfo", fhDelta);
            return okResponse(stateDelta("TYPE_ACT36SIDE", act, stDelta));
        }
    }
}
