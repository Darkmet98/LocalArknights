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
 * G-05: /activity/autochessSeason/* (18 rutas, cliente 38.7.61).
 *
 * <p>Estado de temporada en {@code activity.AUTOCHESS.<actId>} con shape
 * {@code PlayerActAutoChessActivity} (mode/dailyMission/band/protectTs/trophyNum/
 * milestone/match/scene/globalBan/chessSquad) y permanente en
 * {@code autochessSeason} ({@code PlayerAutoChessPerm}: band, trainingModeFin).
 *
 * <p>Límites: el emparejamiento cooperativo (createTeam/joinTeam/startMatch/
 * queryMatch) guarda el estado local y devuelve una sala sin relay; las batallas
 * (guide/multi) devuelven respuesta mínima de battleStart/Finish sin combate real.
 */
@RestController
public class g05Compat {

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

    private static String actIdOf(JSONObject body, String... keys) {
        if (body != null) {
            for (String k : keys) {
                String v = body.getString(k);
                if (v != null && !v.isEmpty()) {
                    return v;
                }
            }
        }
        return "act3autochess";
    }

    private static JSONObject ensureSeasonState(JSONObject userData, String actId) {
        JSONObject activityRoot = ensureObject(userData, "activity");
        JSONObject ac = ensureObject(activityRoot, "AUTOCHESS");
        JSONObject state = ac.getJSONObject(actId);
        if (state == null) {
            state = new JSONObject(true);
            state.put("mode", new JSONObject(true));
            state.put("dailyMission", new JSONObject(true));
            state.put("band", new JSONObject(true));
            state.put("protectTs", 0);
            state.put("trophyNum", 0);
            JSONObject milestone = new JSONObject(true);
            milestone.put("point", 0);
            milestone.put("got", new JSONArray());
            state.put("milestone", milestone);
            JSONObject match = new JSONObject(true);
            match.put("bannedUntilTs", 0);
            state.put("match", match);
            JSONObject scene = new JSONObject(true);
            scene.put("lastMate", new JSONArray());
            state.put("scene", scene);
            state.put("globalBan", false);
            state.put("chessSquad", new JSONObject(true));
            ac.put(actId, state);
        }
        return state;
    }

    private static JSONObject seasonDelta(String actId, JSONObject stateDelta) {
        JSONObject ac = new JSONObject(true);
        ac.put(actId, stateDelta);
        JSONObject activityDelta = new JSONObject(true);
        activityDelta.put("AUTOCHESS", ac);
        JSONObject modified = new JSONObject(true);
        modified.put("activity", activityDelta);
        return modified;
    }

    private static JSONObject poolDelta(String actId, JSONObject chessId, JSONObject slot) {
        JSONObject squad = new JSONObject(true);
        squad.put(chessId.getString("id"), slot);
        JSONObject stDelta = new JSONObject(true);
        stDelta.put("chessSquad", squad);
        return seasonDelta(actId, stDelta);
    }

    // ------------------------------------------------------------------ syncInfo

    @PostMapping(value = {"/activity/autochessSeason/syncInfo"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject syncInfo(@RequestHeader(value = "secret", required = false) String secret,
                               @RequestBody(required = false) JSONObject body,
                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/syncInfo");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actIdOf(body, "actId", "activityId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureSeasonState(userData, act);
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(seasonDelta(act, state));
            out.put("changed", new JSONArray());
            out.put("battleInfo", null);
            return out;
        }
    }

    // ------------------------------------------------------------- chess pool

    private JSONObject setPool(String secret, JSONObject body, HttpServletRequest request,
                               HttpServletResponse response, boolean diy) {
        String logPath = diy ? "/activity/autochessSeason/setChessPoolDiyChar"
                : "/activity/autochessSeason/setChessPoolDeploy";
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] " + logPath);
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actIdOf(body, "actId", "activityId");
        JSONObject pool = body == null ? null
                : body.getJSONObject(diy ? "diyChessPool" : "chessPool");
        if (pool == null) {
            return errorOf(diy ? "diyChessPool 不能为空" : "chessPool 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureSeasonState(userData, act);
            JSONObject chessSquad = ensureObject(state, "chessSquad");
            JSONObject squadDelta = new JSONObject(true);
            for (String chessId : pool.keySet()) {
                JSONObject deploy = pool.getJSONObject(chessId);
                JSONObject slot = new JSONObject(true);
                JSONObject old = chessSquad.getJSONObject(chessId);
                if (old != null) {
                    slot = com.alibaba.fastjson.JSON.parseObject(old.toJSONString());
                }
                slot.put("chessId", chessId);
                if (deploy != null) {
                    if (deploy.containsKey("skillIndex")) {
                        slot.put("skillIndex", deploy.getIntValue("skillIndex"));
                    }
                    if (deploy.containsKey("currentEquip")) {
                        slot.put("currentEquip", deploy.getString("currentEquip"));
                    }
                    if (diy) {
                        slot.put("diyChar", deploy.getString("diyChar"));
                        slot.put("origChessId", deploy.getString("origChessId"));
                        if (!slot.containsKey("charId")) {
                            slot.put("charId", deploy.getString("diyChar"));
                        }
                    }
                }
                chessSquad.put(chessId, slot);
                squadDelta.put(chessId, slot);
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("chessSquad", squadDelta);
            return okResponse(seasonDelta(act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/setChessPoolDeploy"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject setChessPoolDeploy(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        return setPool(secret, body, request, response, false);
    }

    @PostMapping(value = {"/activity/autochessSeason/setChessPoolDiyChar"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject setChessPoolDiyChar(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        return setPool(secret, body, request, response, true);
    }

    @PostMapping(value = {"/activity/autochessSeason/removeChessPoolChar"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject removeChessPoolChar(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/removeChessPoolChar");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String chessId = body == null ? null : body.getString("chessId");
        if (chessId == null || chessId.isEmpty()) {
            return errorOf("chessId 不能为空");
        }
        final String act = actIdOf(body, "actId", "activityId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureSeasonState(userData, act);
            JSONObject chessSquad = ensureObject(state, "chessSquad");
            if (!chessSquad.containsKey(chessId)) {
                return okResponse(new JSONObject(true));
            }
            chessSquad.remove(chessId);
            userDao.setUserData(uid, userData);
            JSONObject squadDelta = new JSONObject(true);
            JSONObject remove = new JSONObject(true);
            remove.put(chessId, null);
            squadDelta.put("chessSquad", remove);
            return okResponse(seasonDelta(act, squadDelta));
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/setChessPoolAssist"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject setChessPoolAssist(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/setChessPoolAssist");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String chessId = body == null ? null : body.getString("assistChessId");
        String assistUid = body == null ? null : body.getString("assistUid");
        if (chessId == null || chessId.isEmpty()) {
            return errorOf("assistChessId 不能为空");
        }
        final String act = actIdOf(body, "actId", "activityId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureSeasonState(userData, act);
            JSONObject chessSquad = ensureObject(state, "chessSquad");
            JSONObject slot = ensureObject(chessSquad, chessId);
            slot.put("chessId", chessId);
            JSONObject assist = new JSONObject(true);
            assist.put("uid", assistUid == null ? "" : assistUid);
            assist.put("nickName", "");
            assist.put("nickNumber", "");
            assist.put("alias", "");
            slot.put("assistInfo", assist);
            userDao.setUserData(uid, userData);
            JSONObject squadDelta = new JSONObject(true);
            squadDelta.put(chessId, slot);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("chessSquad", squadDelta);
            return okResponse(seasonDelta(act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/getFriendCharAssistList"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject getFriendCharAssistList(@RequestHeader(value = "secret", required = false) String secret,
                                              @RequestBody(required = false) JSONObject body,
                                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/getFriendCharAssistList");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONObject out = okResponse(new JSONObject(true));
        out.put("assistList", new JSONArray());
        return out;
    }

    // -------------------------------------------------------------- matchmaking

    private static void saveMatch(JSONObject userData, String teamId, String modeId, String address, String token) {
        JSONObject m = new JSONObject(true);
        m.put("teamId", teamId);
        m.put("modeId", modeId == null ? "" : modeId);
        m.put("serverAddress", address == null ? "" : address);
        m.put("serverToken", token == null ? "" : token);
        m.put("ts", System.currentTimeMillis() / 1000L);
        userData.put("autochessMatch", m);
    }

    @PostMapping(value = {"/activity/autochessSeason/createTeam"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject createTeam(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/createTeam");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String modeId = body == null ? "" : body.getString("modeId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureSeasonState(userData, "act3autochess");
            String teamId = "team_" + UUID.randomUUID().toString().substring(0, 8);
            saveMatch(userData, teamId, modeId, "", "");
            userDao.setUserData(uid, userData);
            JSONObject mod = new JSONObject(true);
            mod.put("autochessMatch", userData.getJSONObject("autochessMatch"));
            JSONObject out = okResponse(mod);
            out.put("teamId", teamId);
            return out;
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/joinTeam"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject joinTeam(@RequestHeader(value = "secret", required = false) String secret,
                               @RequestBody(required = false) JSONObject body,
                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/joinTeam");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String teamId = body == null ? "" : body.getString("teamId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureSeasonState(userData, "act3autochess");
            saveMatch(userData, teamId, "", "", "");
            userDao.setUserData(uid, userData);
            JSONObject mod = new JSONObject(true);
            mod.put("autochessMatch", userData.getJSONObject("autochessMatch"));
            return okResponse(mod);
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/startMatch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject startMatch(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/startMatch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONObject opt = body == null ? null : body.getJSONObject("option");
        String mode = opt == null ? "" : opt.getString("mode");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureSeasonState(userData, "act3autochess");
            saveMatch(userData, "team_" + UUID.randomUUID().toString().substring(0, 8), mode, "", "");
            userDao.setUserData(uid, userData);
            JSONObject mod = new JSONObject(true);
            mod.put("autochessMatch", userData.getJSONObject("autochessMatch"));
            JSONObject out = okResponse(mod);
            out.put("result", 0);
            return out;
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/queryMatch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject queryMatch(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/queryMatch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int needLeave = body == null ? 0 : body.getIntValue("needLeave");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureSeasonState(userData, "act3autochess");
            JSONObject out;
            if (needLeave != 0) {
                userDao.setUserData(uid, userData);
                out = okResponse(new JSONObject(true));
                out.put("result", 1);
                out.put("team", null);
                return out;
            }
            JSONObject match = userData.getJSONObject("autochessMatch");
            String teamId = match == null ? "" : match.getString("teamId");
            String address = match == null ? "" : match.getString("serverAddress");
            String token = match == null ? "" : match.getString("serverToken");
            JSONObject team = new JSONObject(true);
            team.put("teamId", teamId);
            team.put("serverAddress", address);
            team.put("serverToken", token);
            out = okResponse(new JSONObject(true));
            out.put("result", 0);
            out.put("team", team);
            return out;
        }
    }

    // ------------------------------------------------------------------ battles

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

    @PostMapping(value = {"/activity/autochessSeason/startGuideBattle"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject startGuideBattle(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/startGuideBattle");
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
            ensureSeasonState(userData, actIdOf(body, "activityId", "actId"));
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/finishGuideBattle"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject finishGuideBattle(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/finishGuideBattle");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actIdOf(body, "activityId", "actId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject perm = ensureObject(userData, "autochessSeason");
            JSONObject fin = ensureObject(perm, "trainingModeFin");
            fin.put(act, 1);
            ensureSeasonState(userData, act);
            userDao.setUserData(uid, userData);
            JSONObject permDelta = new JSONObject(true);
            JSONObject finDelta = new JSONObject(true);
            finDelta.put(act, 1);
            permDelta.put("trainingModeFin", finDelta);
            JSONObject mod = new JSONObject(true);
            mod.put("autochessSeason", permDelta);
            JSONObject out = okResponse(mod);
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/multiBattleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject multiBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/multiBattleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String sceneId = body == null ? "" : body.getString("sceneId");
        final String act = actIdOf(body, "activityId", "actId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureSeasonState(userData, act);
            JSONObject scene = ensureObject(state, "scene");
            if (!scene.containsKey("lastMate")) {
                scene.put("lastMate", new JSONArray());
            }
            scene.put("sceneId", sceneId);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("scene", scene);
            return startBattleResponse(seasonDelta(act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/multiBattleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject multiBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/multiBattleFinish");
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
            ensureSeasonState(userData, actIdOf(body, "activityId", "actId"));
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/quitSingleGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject quitSingleGame(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/quitSingleGame");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actIdOf(body, "activityId", "actId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureSeasonState(userData, act);
            JSONObject scene = new JSONObject(true);
            scene.put("lastMate", new JSONArray());
            state.put("scene", scene);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("scene", scene);
            return okResponse(seasonDelta(act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/settleGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject settleGame(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/settleGame");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        boolean quitBattle = body != null && body.getBooleanValue("quitBattle");
        final String act = actIdOf(body, "activityId", "actId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureSeasonState(userData, act);
            if (!quitBattle) {
                state.put("trophyNum", state.getIntValue("trophyNum") + 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject info = new JSONObject(true);
            info.put("modeId", "");
            info.put("bandId", "");
            info.put("startTs", 0L);
            info.put("endTs", System.currentTimeMillis() / 1000L);
            info.put("gameFinished", !quitBattle);
            info.put("isViolation", false);
            info.put("bossRecord", new JSONArray());
            info.put("onStageChars", new JSONArray());
            info.put("onStageBond", new JSONArray());
            info.put("teamInfo", new JSONArray());
            info.put("recordInfos", null);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("trophyNum", state.getIntValue("trophyNum"));
            JSONObject out = okResponse(seasonDelta(act, stDelta));
            out.put("result", 0);
            out.put("gameSettleData", info);
            return out;
        }
    }

    @PostMapping(value = {"/activity/autochessSeason/report"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject report(@RequestHeader(value = "secret", required = false) String secret,
                             @RequestBody(required = false) JSONObject body,
                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/report");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        return okResponse(new JSONObject(true));
    }

    @PostMapping(value = {"/activity/autochessSeason/settleLike"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject settleLike(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/autochessSeason/settleLike");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String uidTarget = body == null ? "" : body.getString("uid");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject likes = ensureObject(userData, "autochessLikes");
            if (uidTarget != null && !uidTarget.isEmpty()) {
                likes.put(uidTarget, likes.getIntValue(uidTarget) + 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject mod = new JSONObject(true);
            if (uidTarget != null && !uidTarget.isEmpty()) {
                JSONObject one = new JSONObject(true);
                one.put(uidTarget, likes.getIntValue(uidTarget));
                mod.put("autochessLikes", one);
            }
            return okResponse(mod);
        }
    }
}
