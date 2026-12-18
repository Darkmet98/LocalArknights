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
 * G-07: vecBreakV2 (6), roguelike activity (6), enemyDuel (8) del cliente 38.7.61.
 */
@RestController
public class g07Compat {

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

    private static String actOf(JSONObject body, String def) {
        String a = body == null ? null : body.getString("activityId");
        return a == null || a.isEmpty() ? def : a;
    }

    private static JSONObject stateOf(JSONObject userData, String type, String act, String template) {
        JSONObject activityRoot = ensureObject(userData, "activity");
        JSONObject map = ensureObject(activityRoot, type);
        JSONObject state = map.getJSONObject(act);
        if (state == null) {
            state = new JSONObject(true);
            if ("VEC_BREAK_V2".equals(template)) {
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("got", new JSONArray());
                state.put("milestone", mil);
                state.put("activatedBuff", new JSONArray());
                state.put("defendStages", new JSONObject(true));
            } else if ("ENEMY_DUEL".equals(template)) {
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("got", new JSONArray());
                state.put("milestone", mil);
                state.put("dailyMission", new JSONObject(true));
                state.put("modeInfo", new JSONObject(true));
                state.put("globalBan", false);
            } else if ("ROGUELIKE".equals(template)) {
                state.put("buffToken", 0);
                JSONObject mil = new JSONObject(true);
                mil.put("token", 0);
                mil.put("rewards", new JSONObject(true));
                state.put("milestone", mil);
                JSONObject game = new JSONObject(true);
                game.put("lastTs", 0L);
                state.put("game", game);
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

    // =============================================================== vecBreakV2

    @PostMapping(value = {"/activity/vecBreakV2/changeBuffList"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject vecChangeBuffList(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/vecBreakV2/changeBuffList");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray buffList = body == null ? null : body.getJSONArray("buffList");
        if (buffList == null) {
            return errorOf("buffList 不能为空");
        }
        final String act = actOf(body, "act3break");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "VEC_BREAK_V2", act, "VEC_BREAK_V2");
            state.put("activatedBuff", buffList);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("activatedBuff", buffList);
            return okResponse(stateDelta("VEC_BREAK_V2", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/vecBreakV2/setDefend"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject vecSetDefend(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/vecBreakV2/setDefend");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? null : body.getString("stageId");
        JSONArray squadSlots = body == null ? null : body.getJSONArray("squadSlots");
        if (stageId == null || stageId.isEmpty()) {
            return errorOf("stageId 不能为空");
        }
        final String act = actOf(body, "act3break");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "VEC_BREAK_V2", act, "VEC_BREAK_V2");
            JSONObject defendStages = ensureObject(state, "defendStages");
            JSONObject entry = new JSONObject(true);
            entry.put("stageId", stageId);
            entry.put("defendSquad", squadSlots == null ? new JSONArray() : squadSlots);
            entry.put("recvTimeLimited", false);
            entry.put("recvNormal", false);
            defendStages.put(stageId, entry);
            userDao.setUserData(uid, userData);
            JSONObject dsDelta = new JSONObject(true);
            dsDelta.put(stageId, entry);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("defendStages", dsDelta);
            return okResponse(stateDelta("VEC_BREAK_V2", act, stDelta));
        }
    }

    private JSONObject vecBattleStart(String secret, JSONObject body, HttpServletRequest request,
                                      HttpServletResponse response, String logPath) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] " + logPath);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act3break");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "VEC_BREAK_V2", act, "VEC_BREAK_V2");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/vecBreakV2/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject vecBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        return vecBattleStart(secret, body, request, response, "/activity/vecBreakV2/battleStart");
    }

    @PostMapping(value = {"/activity/vecBreakV2/defendBattleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject vecDefendBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        return vecBattleStart(secret, body, request, response, "/activity/vecBreakV2/defendBattleStart");
    }

    private JSONObject vecBattleFinish(String secret, JSONObject body, HttpServletRequest request,
                                       HttpServletResponse response, String logPath, boolean defend) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] " + logPath);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act3break");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "VEC_BREAK_V2", act, "VEC_BREAK_V2");
            JSONObject modified = new JSONObject(true);
            if (defend) {
                String stageId = body == null ? null : body.getString("stageId");
                if (stageId != null && !stageId.isEmpty()) {
                    JSONObject defendStages = ensureObject(state, "defendStages");
                    JSONObject entry = defendStages.getJSONObject(stageId);
                    if (entry == null) {
                        entry = new JSONObject(true);
                        entry.put("stageId", stageId);
                        entry.put("defendSquad", new JSONArray());
                        entry.put("recvTimeLimited", false);
                        entry.put("recvNormal", false);
                        defendStages.put(stageId, entry);
                    }
                    entry.put("recvNormal", true);
                    JSONObject dsDelta = new JSONObject(true);
                    dsDelta.put(stageId, entry);
                    JSONObject stDelta = new JSONObject(true);
                    stDelta.put("defendStages", dsDelta);
                    modified = stateDelta("VEC_BREAK_V2", act, stDelta);
                }
            }
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(modified);
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/vecBreakV2/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject vecBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        return vecBattleFinish(secret, body, request, response, "/activity/vecBreakV2/battleFinish", false);
    }

    @PostMapping(value = {"/activity/vecBreakV2/defendBattleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject vecDefendBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                            @RequestBody(required = false) JSONObject body,
                                            HttpServletRequest request, HttpServletResponse response) {
        return vecBattleFinish(secret, body, request, response, "/activity/vecBreakV2/defendBattleFinish", true);
    }

    // ======================================================== roguelike activity

    @PostMapping(value = {"/activity/roguelike/createGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject rogueCreateGame(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/roguelike/createGame");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act12d6");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "ROGUELIKE", act, "ROGUELIKE");
            JSONObject game = ensureObject(state, "game");
            game.put("lastTs", System.currentTimeMillis() / 1000L);
            game.put("mode", body == null ? "" : body.getString("mode"));
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("game", game);
            return okResponse(stateDelta("ROGUELIKE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/roguelike/finishGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject rogueFinishGame(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        return rogueEnd(secret, body, request, response, false);
    }

    @PostMapping(value = {"/activity/roguelike/giveUpGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject rogueGiveUpGame(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        return rogueEnd(secret, body, request, response, true);
    }

    private JSONObject rogueEnd(String secret, JSONObject body, HttpServletRequest request,
                                HttpServletResponse response, boolean giveUp) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request)
                + "] /activity/roguelike/" + (giveUp ? "giveUpGame" : "finishGame"));
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act12d6");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "ROGUELIKE", act, "ROGUELIKE");
            JSONObject game = ensureObject(state, "game");
            game.put("lastTs", System.currentTimeMillis() / 1000L);
            if (!giveUp) {
                JSONObject mil = ensureObject(state, "milestone");
                mil.put("token", mil.getIntValue("token") + 1);
            }
            game.put("mode", "");
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("game", game);
            stDelta.put("milestone", state.getJSONObject("milestone"));
            return okResponse(stateDelta("ROGUELIKE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/roguelike/milestoneReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject rogueMilestoneReward(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/roguelike/milestoneReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String mid = body == null ? null : body.getString("mid");
        if (mid == null || mid.isEmpty()) {
            return errorOf("mid 不能为空");
        }
        final String act = actOf(body, "act12d6");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "ROGUELIKE", act, "ROGUELIKE");
            JSONObject mil = ensureObject(state, "milestone");
            JSONObject rewards = ensureObject(mil, "rewards");
            rewards.put(mid, System.currentTimeMillis() / 1000L);
            userDao.setUserData(uid, userData);
            JSONObject milDelta = new JSONObject(true);
            milDelta.put("rewards", rewards);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", milDelta);
            return okResponse(stateDelta("ROGUELIKE", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/roguelike/milestoneRewardTryBest"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject rogueMilestoneRewardTryBest(@RequestHeader(value = "secret", required = false) String secret,
                                                  @RequestBody(required = false) JSONObject body,
                                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/roguelike/milestoneRewardTryBest");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act12d6");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "ROGUELIKE", act, "ROGUELIKE");
            userDao.setUserData(uid, userData);
            return okResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/roguelike/upgradeOutBuff"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject rogueUpgradeOutBuff(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/roguelike/upgradeOutBuff");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String buffId = body == null ? null : body.getString("buffId");
        if (buffId == null || buffId.isEmpty()) {
            return errorOf("buffId 不能为空");
        }
        final String act = actOf(body, "act12d6");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "ROGUELIKE", act, "ROGUELIKE");
            JSONObject mil = ensureObject(state, "milestone");
            JSONObject rewards = ensureObject(mil, "rewards");
            rewards.put(buffId, System.currentTimeMillis() / 1000L);
            if (state.getIntValue("buffToken") > 0) {
                state.put("buffToken", state.getIntValue("buffToken") - 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("buffToken", state.getIntValue("buffToken"));
            stDelta.put("milestone", mil);
            return okResponse(stateDelta("ROGUELIKE", act, stDelta));
        }
    }

    // ================================================================= enemyDuel

    private static JSONObject duelTeam(JSONObject userData) {
        JSONObject t = userData == null ? null : userData.getJSONObject("enemyDuelTeam");
        if (t == null) {
            t = new JSONObject(true);
            t.put("teamId", "");
            t.put("serverAddress", "");
            t.put("serverToken", "");
            t.put("modeId", "");
        }
        return t;
    }

    @PostMapping(value = {"/activity/enemyDuel/createTeam"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject duelCreateTeam(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/enemyDuel/createTeam");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String modeId = body == null ? "" : body.getString("modeId");
        final String act = actOf(body, "act3enemyduel");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "ENEMY_DUEL", act, "ENEMY_DUEL");
            JSONObject t = new JSONObject(true);
            t.put("teamId", "team_" + UUID.randomUUID().toString().substring(0, 8));
            t.put("serverAddress", "");
            t.put("serverToken", "");
            t.put("modeId", modeId == null ? "" : modeId);
            userData.put("enemyDuelTeam", t);
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("result", 0);
            JSONObject team = new JSONObject(true);
            team.put("teamId", t.getString("teamId"));
            team.put("serverAddress", "");
            team.put("serverToken", "");
            out.put("team", team);
            return out;
        }
    }

    @PostMapping(value = {"/activity/enemyDuel/joinTeam"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject duelJoinTeam(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/enemyDuel/joinTeam");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String teamId = body == null ? "" : body.getString("teamId");
        final String act = actOf(body, "act3enemyduel");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "ENEMY_DUEL", act, "ENEMY_DUEL");
            JSONObject t = new JSONObject(true);
            t.put("teamId", teamId == null ? "" : teamId);
            t.put("serverAddress", "");
            t.put("serverToken", "");
            t.put("modeId", "");
            userData.put("enemyDuelTeam", t);
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("result", 0);
            JSONObject team = new JSONObject(true);
            team.put("modeId", "");
            out.put("team", team);
            return out;
        }
    }

    @PostMapping(value = {"/activity/enemyDuel/startMatch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject duelStartMatch(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/enemyDuel/startMatch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String modeId = body == null ? "" : body.getString("modeId");
        final String act = actOf(body, "act3enemyduel");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "ENEMY_DUEL", act, "ENEMY_DUEL");
            JSONObject t = new JSONObject(true);
            t.put("teamId", "team_" + UUID.randomUUID().toString().substring(0, 8));
            t.put("serverAddress", "");
            t.put("serverToken", "");
            t.put("modeId", modeId == null ? "" : modeId);
            userData.put("enemyDuelTeam", t);
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("result", 0);
            return out;
        }
    }

    @PostMapping(value = {"/activity/enemyDuel/queryMatch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject duelQueryMatch(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/enemyDuel/queryMatch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        boolean needLeave = body != null && body.getBooleanValue("needLeave");
        final String act = actOf(body, "act3enemyduel");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "ENEMY_DUEL", act, "ENEMY_DUEL");
            JSONObject out = okResponse(new JSONObject(true));
            out.put("result", needLeave ? 1 : 0);
            JSONObject t = duelTeam(userData);
            JSONObject team = new JSONObject(true);
            team.put("teamId", t.getString("teamId"));
            team.put("serverAddress", t.getString("serverAddress"));
            team.put("serverToken", t.getString("serverToken"));
            out.put("team", team);
            out.put("info", "");
            out.put("playerCnt", 1);
            return out;
        }
    }

    @PostMapping(value = {"/activity/enemyDuel/singleBattleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject duelSingleBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                            @RequestBody(required = false) JSONObject body,
                                            HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/enemyDuel/singleBattleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act3enemyduel");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "ENEMY_DUEL", act, "ENEMY_DUEL");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/enemyDuel/multiBattleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject duelMultiBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/enemyDuel/multiBattleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act3enemyduel");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "ENEMY_DUEL", act, "ENEMY_DUEL");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/enemyDuel/singleBattleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject duelSingleBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                             @RequestBody(required = false) JSONObject body,
                                             HttpServletRequest request, HttpServletResponse response) {
        return duelFinish(secret, body, request, response, false);
    }

    @PostMapping(value = {"/activity/enemyDuel/multiBattleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject duelMultiBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                            @RequestBody(required = false) JSONObject body,
                                            HttpServletRequest request, HttpServletResponse response) {
        return duelFinish(secret, body, request, response, true);
    }

    private JSONObject duelFinish(String secret, JSONObject body, HttpServletRequest request,
                                  HttpServletResponse response, boolean multi) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request)
                + "] /activity/enemyDuel/" + (multi ? "multiBattleFinish" : "singleBattleFinish"));
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act3enemyduel");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "ENEMY_DUEL", act, "ENEMY_DUEL");
            JSONObject mil = ensureObject(state, "milestone");
            mil.put("point", mil.getIntValue("point") + (multi ? 2 : 1));
            userDao.setUserData(uid, userData);
            JSONObject milDelta = new JSONObject(true);
            milDelta.put("point", mil.getIntValue("point"));
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", milDelta);
            JSONObject out = okResponse(stateDelta("ENEMY_DUEL", act, stDelta));
            out.put("rewards", new JSONArray());
            return out;
        }
    }
}
