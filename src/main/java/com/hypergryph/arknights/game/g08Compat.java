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
 * G-08: bossRush (4), interlock (4), act1vhalfidle (12) del cliente 38.7.61.
 */
@RestController
public class g08Compat {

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

    private static JSONObject stateOf(JSONObject userData, String type, String act, String kind) {
        JSONObject activityRoot = ensureObject(userData, "activity");
        JSONObject map = ensureObject(activityRoot, type);
        JSONObject state = map.getJSONObject(act);
        if (state == null) {
            state = new JSONObject(true);
            if ("BOSS_RUSH".equals(kind)) {
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("got", new JSONArray());
                state.put("milestone", mil);
                JSONObject relic = new JSONObject(true);
                JSONObject token = new JSONObject(true);
                token.put("current", 0);
                token.put("total", 0);
                relic.put("token", token);
                relic.put("unlockedRelicLevelDic", new JSONObject(true));
                relic.put("selectingRelicId", "");
                state.put("relic", relic);
                state.put("bestWaveDic", new JSONObject(true));
            } else if ("INTERLOCK".equals(kind)) {
                state.put("milestoneCoin", 0);
                state.put("milestoneGot", new JSONArray());
                state.put("specialDefendStageId", "");
                state.put("defend", new JSONObject(true));
                state.put("squad", new JSONObject(true));
            } else if ("HALFIDLE".equals(kind)) {
                state.put("coin", 0);
                JSONObject troop = new JSONObject(true);
                troop.put("chars", new JSONObject(true));
                troop.put("trap", new JSONArray());
                troop.put("npc", new JSONArray());
                troop.put("assist", new JSONArray());
                troop.put("extraAssist", false);
                state.put("troop", troop);
                state.put("stage", new JSONObject(true));
                JSONObject prod = new JSONObject(true);
                prod.put("rate", new JSONObject(true));
                prod.put("product", new JSONObject(true));
                prod.put("refreshTs", 0L);
                prod.put("harvestTs", 0L);
                state.put("production", prod);
                JSONObject rec = new JSONObject(true);
                rec.put("poolGain", new JSONObject(true));
                rec.put("poolTimes", new JSONObject(true));
                state.put("recruit", rec);
                JSONObject mil = new JSONObject(true);
                mil.put("point", 0);
                mil.put("got", new JSONArray());
                state.put("milestone", mil);
                state.put("inventory", new JSONObject(true));
                JSONObject tech = new JSONObject(true);
                tech.put("unlock", new JSONArray());
                state.put("tech", tech);
                state.put("globalBan", false);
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

    // ------------------------------------------------------------------ bossRush

    @PostMapping(value = {"/activity/bossRush/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject brBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/bossRush/battleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act6bossrush");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            stateOf(userData, "BOSS_RUSH", act, "BOSS_RUSH");
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/bossRush/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject brBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/bossRush/battleFinish");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act6bossrush");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "BOSS_RUSH", act, "BOSS_RUSH");
            JSONObject mil = ensureObject(state, "milestone");
            mil.put("point", mil.getIntValue("point") + 1);
            userDao.setUserData(uid, userData);
            JSONObject milDelta = new JSONObject(true);
            milDelta.put("point", mil.getIntValue("point"));
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", milDelta);
            JSONObject out = okResponse(stateDelta("BOSS_RUSH", act, stDelta));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/bossRush/relicSelect"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject brRelicSelect(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/bossRush/relicSelect");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String relicId = body == null ? null : body.getString("relicId");
        if (relicId == null || relicId.isEmpty()) {
            return errorOf("relicId 不能为空");
        }
        final String act = actOf(body, "act6bossrush");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "BOSS_RUSH", act, "BOSS_RUSH");
            JSONObject relic = ensureObject(state, "relic");
            relic.put("selectingRelicId", relicId);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("relic", relic);
            return okResponse(stateDelta("BOSS_RUSH", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/bossRush/relicUpgrade"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject brRelicUpgrade(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/bossRush/relicUpgrade");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String relicId = body == null ? null : body.getString("relicId");
        if (relicId == null || relicId.isEmpty()) {
            return errorOf("relicId 不能为空");
        }
        final String act = actOf(body, "act6bossrush");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "BOSS_RUSH", act, "BOSS_RUSH");
            JSONObject relic = ensureObject(state, "relic");
            JSONObject levels = ensureObject(relic, "unlockedRelicLevelDic");
            levels.put(relicId, levels.getIntValue(relicId) + 1);
            JSONObject token = ensureObject(relic, "token");
            if (token.getIntValue("current") > 0) {
                token.put("current", token.getIntValue("current") - 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("relic", relic);
            return okResponse(stateDelta("BOSS_RUSH", act, stDelta));
        }
    }

    // ----------------------------------------------------------------- interlock

    @PostMapping(value = {"/activity/interlock/milestone"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject inMilestone(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/interlock/milestone");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String mid = body == null ? null : body.getString("mid");
        if (mid == null || mid.isEmpty()) {
            return errorOf("mid 不能为空");
        }
        final String act = actOf(body, "act1lock");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "INTERLOCK", act, "INTERLOCK");
            JSONArray got = state.getJSONArray("milestoneGot");
            if (got == null) {
                got = new JSONArray();
                state.put("milestoneGot", got);
            }
            if (!got.contains(mid)) {
                got.add(mid);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestoneGot", got);
            return okResponse(stateDelta("INTERLOCK", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/interlock/milestoneBatch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject inMilestoneBatch(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/interlock/milestoneBatch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act1lock");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "INTERLOCK", act, "INTERLOCK");
            JSONArray got = state.getJSONArray("milestoneGot");
            if (got == null) {
                got = new JSONArray();
                state.put("milestoneGot", got);
            }
            JSONObject at = simpleCompat.activityTable();
            JSONObject interlock = at == null ? null : at.getJSONObject("activity");
            JSONObject typ = interlock == null ? null : interlock.getJSONObject("INTERLOCK");
            JSONObject data = typ == null ? null : typ.getJSONObject(act);
            JSONArray items = data == null ? null : data.getJSONArray("mileStoneItemList");
            if (items != null) {
                for (int i = 0; i < items.size(); i++) {
                    JSONObject it = items.getJSONObject(i);
                    if (it == null) {
                        continue;
                    }
                    String id = it.getString("id");
                    if (id == null) {
                        id = it.getString("mileStoneId");
                    }
                    if (id != null && !got.contains(id)) {
                        got.add(id);
                    }
                }
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestoneGot", got);
            return okResponse(stateDelta("INTERLOCK", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/interlock/setDefend"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject inSetDefend(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/interlock/setDefend");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? null : body.getString("stageId");
        boolean isDefend = body != null && body.getBooleanValue("isDefend");
        if (stageId == null || stageId.isEmpty()) {
            return errorOf("stageId 不能为空");
        }
        final String act = actOf(body, "act1lock");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "INTERLOCK", act, "INTERLOCK");
            String cur = state.getString("specialDefendStageId");
            if (isDefend) {
                state.put("specialDefendStageId", stageId);
            } else if (stageId.equals(cur)) {
                state.put("specialDefendStageId", "");
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("specialDefendStageId", state.getString("specialDefendStageId"));
            return okResponse(stateDelta("INTERLOCK", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/interlock/setSquad"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject inSetSquad(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/interlock/setSquad");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? null : body.getString("stageId");
        JSONArray squad = body == null ? null : body.getJSONArray("squad");
        if (stageId == null || stageId.isEmpty()) {
            return errorOf("stageId 不能为空");
        }
        final String act = actOf(body, "act1lock");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "INTERLOCK", act, "INTERLOCK");
            JSONObject squads = ensureObject(state, "squad");
            squads.put(stageId, squad == null ? new JSONArray() : squad);
            userDao.setUserData(uid, userData);
            JSONObject sqDelta = new JSONObject(true);
            sqDelta.put(stageId, squads.get(stageId));
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("squad", sqDelta);
            return okResponse(stateDelta("INTERLOCK", act, stDelta));
        }
    }

    // -------------------------------------------------------------- act1vhalfidle

    private static JSONObject ensureChar(JSONObject state, String charId) {
        JSONObject troop = ensureObject(state, "troop");
        JSONObject chars = ensureObject(troop, "chars");
        JSONObject ch = chars.getJSONObject(charId);
        if (ch == null) {
            ch = new JSONObject(true);
            ch.put("instId", 0);
            ch.put("charId", charId);
            ch.put("level", 1);
            ch.put("skillLvlWithSpec", 1);
            ch.put("evolvePhase", 0);
            ch.put("isAssist", false);
            ch.put("defaultSkillId", "");
            ch.put("defaultEquipId", "");
            chars.put(charId, ch);
        }
        return ch;
    }

    @PostMapping(value = {"/activity/act1vhalfidle/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/battleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? null : body.getString("stageId");
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            if (stageId != null && !stageId.isEmpty()) {
                JSONObject stages = ensureObject(state, "stage");
                if (!stages.containsKey(stageId)) {
                    stages.put(stageId, new JSONObject(true));
                }
            }
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/battleFinish");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject mil = ensureObject(state, "milestone");
            mil.put("point", mil.getIntValue("point") + 1);
            userDao.setUserData(uid, userData);
            JSONObject milDelta = new JSONObject(true);
            milDelta.put("point", mil.getIntValue("point"));
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", milDelta);
            JSONObject out = okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
            out.put("rewards", new JSONArray());
            out.put("items", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/upgradeChar"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiUpgradeChar(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/upgradeChar");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String charId = body == null ? null : body.getString("charId");
        int dest = body == null ? 1 : body.getIntValue("destLvl");
        if (charId == null || charId.isEmpty()) {
            return errorOf("charId 不能为空");
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject ch = ensureChar(state, charId);
            ch.put("level", dest);
            userDao.setUserData(uid, userData);
            JSONObject charsDelta = new JSONObject(true);
            charsDelta.put(charId, ch);
            JSONObject troopDelta = new JSONObject(true);
            troopDelta.put("chars", charsDelta);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("troop", troopDelta);
            return okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/upgradeSkill"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiUpgradeSkill(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/upgradeSkill");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String charId = body == null ? null : body.getString("charId");
        int dest = body == null ? 1 : body.getIntValue("destLvl");
        if (charId == null || charId.isEmpty()) {
            return errorOf("charId 不能为空");
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject ch = ensureChar(state, charId);
            ch.put("skillLvlWithSpec", dest);
            userDao.setUserData(uid, userData);
            JSONObject charsDelta = new JSONObject(true);
            charsDelta.put(charId, ch);
            JSONObject troopDelta = new JSONObject(true);
            troopDelta.put("chars", charsDelta);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("troop", troopDelta);
            return okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/evolveChar"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiEvolveChar(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/evolveChar");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String charId = body == null ? null : body.getString("charId");
        int dest = body == null ? 0 : body.getIntValue("destEvolvePhase");
        if (charId == null || charId.isEmpty()) {
            return errorOf("charId 不能为空");
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject ch = ensureChar(state, charId);
            ch.put("evolvePhase", dest);
            userDao.setUserData(uid, userData);
            JSONObject charsDelta = new JSONObject(true);
            charsDelta.put(charId, ch);
            JSONObject troopDelta = new JSONObject(true);
            troopDelta.put("chars", charsDelta);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("troop", troopDelta);
            return okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/recruitNormal"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiRecruitNormal(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/recruitNormal");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String poolId = body == null ? "" : body.getString("poolId");
        int count = body == null ? 1 : body.getIntValue("count");
        if (count <= 0) {
            count = 1;
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject rec = ensureObject(state, "recruit");
            JSONObject times = ensureObject(rec, "poolTimes");
            times.put(poolId, times.getIntValue(poolId) + count);
            userDao.setUserData(uid, userData);
            JSONObject recDelta = new JSONObject(true);
            JSONObject tDelta = new JSONObject(true);
            tDelta.put(poolId, times.getIntValue(poolId));
            recDelta.put("poolTimes", tDelta);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("recruit", recDelta);
            return okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/recruitDirect"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiRecruitDirect(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/recruitDirect");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String poolId = body == null ? "" : body.getString("poolId");
        String charId = body == null ? null : body.getString("charId");
        if (charId == null || charId.isEmpty()) {
            return errorOf("charId 不能为空");
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject rec = ensureObject(state, "recruit");
            JSONObject poolGain = ensureObject(rec, "poolGain");
            JSONArray gains = poolGain.getJSONArray(poolId);
            if (gains == null) {
                gains = new JSONArray();
                poolGain.put(poolId, gains);
            }
            if (!gains.contains(charId)) {
                gains.add(charId);
            }
            ensureChar(state, charId);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("recruit", rec);
            return okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/refreshProduct"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiRefreshProduct(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/refreshProduct");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject prod = ensureObject(state, "production");
            prod.put("refreshTs", System.currentTimeMillis() / 1000L);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("production", prod);
            return okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/replaceRate"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiReplaceRate(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/replaceRate");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? "" : body.getString("stageId");
        int replace = body == null ? 0 : body.getIntValue("replace");
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject prod = ensureObject(state, "production");
            JSONObject rate = ensureObject(prod, "rate");
            rate.put(stageId, replace);
            userDao.setUserData(uid, userData);
            JSONObject rDelta = new JSONObject(true);
            rDelta.put(stageId, replace);
            JSONObject pDelta = new JSONObject(true);
            pDelta.put("rate", rDelta);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("production", pDelta);
            return okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/harvest"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiHarvest(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/harvest");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject prod = ensureObject(state, "production");
            prod.put("harvestTs", System.currentTimeMillis() / 1000L);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("production", prod);
            JSONObject out = okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
            out.put("items", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/unlockTech"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiUnlockTech(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/unlockTech");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String techId = body == null ? null : body.getString("techId");
        if (techId == null || techId.isEmpty()) {
            return errorOf("techId 不能为空");
        }
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject tech = ensureObject(state, "tech");
            JSONArray unlock = tech.getJSONArray("unlock");
            if (unlock == null) {
                unlock = new JSONArray();
                tech.put("unlock", unlock);
            }
            if (!unlock.contains(techId)) {
                unlock.add(techId);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("tech", tech);
            JSONObject out = okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
            out.put("item", null);
            return out;
        }
    }

    @PostMapping(value = {"/activity/act1vhalfidle/setAssistChar"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject hiSetAssist(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/act1vhalfidle/setAssistChar");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int index = body == null ? 0 : body.getIntValue("index");
        JSONObject assist = body == null ? null : body.getJSONObject("assistFriend");
        final String act = actOf(body, "act1vhalfidle");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = stateOf(userData, "HALFIDLE_VERIFY1", act, "HALFIDLE");
            JSONObject troop = ensureObject(state, "troop");
            JSONArray arr = troop.getJSONArray("assist");
            if (arr == null) {
                arr = new JSONArray();
                troop.put("assist", arr);
            }
            while (arr.size() <= index) {
                arr.add(new JSONObject(true));
            }
            arr.set(index, assist == null ? new JSONObject(true) : assist);
            troop.put("extraAssist", true);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("troop", troop);
            return okResponse(stateDelta("HALFIDLE_VERIFY1", act, stDelta));
        }
    }
}
