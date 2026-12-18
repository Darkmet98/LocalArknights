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
 * G-06: /activity/multiplayerV3/* (17 rutas, cliente 38.7.61).
 *
 * <p>Estado en {@code activity.MULTIPLAY_V3.<actId>} con shape
 * {@code PlayerMultiV3Activity}. El cooperativo en tiempo real necesita
 * relay/sala; aquí se mantiene el estado local, el emparejamiento devuelve
 * sala local sin serverAddress/serverToken y las batallas respuesta mínima.
 */
@RestController
public class g06Compat {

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

    private static String actOf(JSONObject body) {
        String a = body == null ? null : body.getString("activityId");
        return a == null || a.isEmpty() ? "act2multi" : a;
    }

    private static JSONObject ensureState(JSONObject userData, String act) {
        JSONObject activityRoot = ensureObject(userData, "activity");
        JSONObject map = ensureObject(activityRoot, "MULTIPLAY_V3");
        JSONObject state = map.getJSONObject(act);
        if (state == null) {
            state = new JSONObject(true);
            JSONObject collection = new JSONObject(true);
            JSONObject info = new JSONObject(true);
            info.put("finishCnt", 0);
            info.put("mentorCnt", 0);
            info.put("likeCnt", 0);
            collection.put("info", info);
            JSONObject title = new JSONObject(true);
            title.put("unlock", new JSONArray());
            title.put("select", new JSONArray());
            collection.put("title", title);
            JSONObject photo = new JSONObject(true);
            photo.put("template", new JSONObject(true));
            photo.put("album", new JSONObject(true));
            collection.put("photo", photo);
            state.put("collection", collection);
            JSONObject troop = new JSONObject(true);
            JSONObject buff = new JSONObject(true);
            buff.put("unlock", new JSONArray());
            buff.put("coin", 0);
            buff.put("star", 0);
            troop.put("buff", buff);
            troop.put("squads", new JSONObject(true));
            state.put("troop", troop);
            JSONObject match = new JSONObject(true);
            match.put("bannedUntilTs", 0);
            match.put("lastModeList", new JSONArray());
            match.put("lastMentorType", 0);
            match.put("lastReverse", 0);
            state.put("match", match);
            JSONObject milestone = new JSONObject(true);
            milestone.put("point", 0);
            milestone.put("got", new JSONArray());
            state.put("milestone", milestone);
            JSONObject daily = new JSONObject(true);
            daily.put("process", 0);
            daily.put("state", 0);
            state.put("daily", daily);
            state.put("stage", new JSONObject(true));
            JSONObject scene = new JSONObject(true);
            scene.put("lastMate", new JSONArray());
            state.put("scene", scene);
            state.put("globalBan", false);
            map.put(act, state);
        }
        return state;
    }

    private static JSONObject stateDelta(String act, JSONObject stateDelta) {
        JSONObject map = new JSONObject(true);
        map.put(act, stateDelta);
        JSONObject activityDelta = new JSONObject(true);
        activityDelta.put("MULTIPLAY_V3", map);
        JSONObject modified = new JSONObject(true);
        modified.put("activity", activityDelta);
        return modified;
    }

    private static JSONObject teamOf(JSONObject userData) {
        JSONObject t = userData == null ? null : userData.getJSONObject("multiV3Team");
        if (t == null) {
            t = new JSONObject(true);
            t.put("teamId", "");
            t.put("mentorUid", "");
            t.put("serverAddress", "");
            t.put("serverToken", "");
        }
        return t;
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

    @PostMapping(value = {"/activity/multiplayerV3/getInfo"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject getInfo(@RequestHeader(value = "secret", required = false) String secret,
                              @RequestBody(required = false) JSONObject body,
                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/getInfo");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            userDao.setUserData(uid, userData);
            return okResponse(stateDelta(act, state));
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/changeTitle"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject changeTitle(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/changeTitle");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray select = body == null ? null : body.getJSONArray("select");
        if (select == null) {
            return errorOf("select 不能为空");
        }
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject collection = ensureObject(state, "collection");
            JSONObject title = ensureObject(collection, "title");
            title.put("select", select);
            userDao.setUserData(uid, userData);
            JSONObject colDelta = new JSONObject(true);
            colDelta.put("title", title);
            JSONObject wrap = new JSONObject(true);
            wrap.put("collection", colDelta);
            return okResponse(stateDelta(act, wrap));
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/changePhoto"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject changePhoto(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/changePhoto");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String week = body == null ? "" : body.getString("weekRewardId");
        String templateId = body == null ? "" : body.getString("templateId");
        String photoInstId = body == null ? "" : body.getString("photoInstId");
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject collection = ensureObject(state, "collection");
            JSONObject photo = ensureObject(collection, "photo");
            JSONObject album = ensureObject(photo, "album");
            JSONObject entry = album.getJSONObject(week);
            if (entry == null) {
                entry = new JSONObject(true);
                entry.put("commit", false);
                entry.put("slot", new JSONObject(true));
                album.put(week, entry);
            }
            JSONObject slots = ensureObject(entry, "slot");
            slots.put(templateId, photoInstId);
            userDao.setUserData(uid, userData);
            JSONObject colDelta = new JSONObject(true);
            colDelta.put("photo", photo);
            JSONObject wrap = new JSONObject(true);
            wrap.put("collection", colDelta);
            return okResponse(stateDelta(act, wrap));
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/commitAlbum"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject commitAlbum(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/commitAlbum");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String week = body == null ? "" : body.getString("weekRewardId");
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject collection = ensureObject(state, "collection");
            JSONObject photo = ensureObject(collection, "photo");
            JSONObject album = ensureObject(photo, "album");
            JSONObject entry = album.getJSONObject(week);
            if (entry == null) {
                entry = new JSONObject(true);
                entry.put("slot", new JSONObject(true));
                album.put(week, entry);
            }
            entry.put("commit", true);
            userDao.setUserData(uid, userData);
            JSONObject colDelta = new JSONObject(true);
            colDelta.put("photo", photo);
            JSONObject wrap = new JSONObject(true);
            wrap.put("collection", colDelta);
            return okResponse(stateDelta(act, wrap));
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/unlockBuff"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject unlockBuff(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/unlockBuff");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String buffId = body == null ? null : body.getString("buffId");
        if (buffId == null || buffId.isEmpty()) {
            return errorOf("buffId 不能为空");
        }
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject troop = ensureObject(state, "troop");
            JSONObject buff = ensureObject(troop, "buff");
            JSONArray unlock = buff.getJSONArray("unlock");
            if (unlock == null) {
                unlock = new JSONArray();
                buff.put("unlock", unlock);
            }
            if (!unlock.contains(buffId)) {
                unlock.add(buffId);
            }
            userDao.setUserData(uid, userData);
            JSONObject troopDelta = new JSONObject(true);
            troopDelta.put("buff", buff);
            JSONObject wrap = new JSONObject(true);
            wrap.put("troop", troopDelta);
            return okResponse(stateDelta(act, wrap));
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/setBuff"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject setBuff(@RequestHeader(value = "secret", required = false) String secret,
                              @RequestBody(required = false) JSONObject body,
                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/setBuff");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String modeType = body == null ? "NONE" : String.valueOf(body.get("modeType"));
        String buffId = body == null ? "" : body.getString("buffId");
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject troop = ensureObject(state, "troop");
            JSONObject squads = ensureObject(troop, "squads");
            JSONObject sq = ensureObject(squads, modeType);
            sq.put("buffId", buffId == null ? "" : buffId);
            if (!sq.containsKey("prefer")) {
                sq.put("prefer", new JSONArray());
            }
            if (!sq.containsKey("backup")) {
                sq.put("backup", new JSONArray());
            }
            userDao.setUserData(uid, userData);
            JSONObject squadsDelta = new JSONObject(true);
            squadsDelta.put(modeType, sq);
            JSONObject troopDelta = new JSONObject(true);
            troopDelta.put("squads", squadsDelta);
            JSONObject wrap = new JSONObject(true);
            wrap.put("troop", troopDelta);
            return okResponse(stateDelta(act, wrap));
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/setSquads"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject setSquads(@RequestHeader(value = "secret", required = false) String secret,
                                @RequestBody(required = false) JSONObject body,
                                HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/setSquads");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String modeType = body == null ? "NONE" : String.valueOf(body.get("modeType"));
        JSONArray prefer = body == null ? null : body.getJSONArray("prefer");
        JSONArray backup = body == null ? null : body.getJSONArray("backup");
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject troop = ensureObject(state, "troop");
            JSONObject squads = ensureObject(troop, "squads");
            JSONObject sq = ensureObject(squads, modeType);
            sq.put("prefer", mapSquadItems(prefer));
            sq.put("backup", mapSquadItems(backup));
            if (!sq.containsKey("buffId")) {
                sq.put("buffId", "");
            }
            userDao.setUserData(uid, userData);
            JSONObject squadsDelta = new JSONObject(true);
            squadsDelta.put(modeType, sq);
            JSONObject troopDelta = new JSONObject(true);
            troopDelta.put("squads", squadsDelta);
            JSONObject wrap = new JSONObject(true);
            wrap.put("troop", troopDelta);
            return okResponse(stateDelta(act, wrap));
        }
    }

    private static JSONArray mapSquadItems(JSONArray list) {
        JSONArray out = new JSONArray();
        if (list == null) {
            return out;
        }
        for (int i = 0; i < list.size(); i++) {
            JSONObject s = list.getJSONObject(i);
            if (s == null) {
                continue;
            }
            JSONObject item = new JSONObject(true);
            item.put("innerInstId", s.containsKey("innerInstId")
                    ? s.getIntValue("innerInstId") : s.getIntValue("charInstId"));
            out.add(item);
        }
        return out;
    }

    @PostMapping(value = {"/activity/multiplayerV3/createTeam"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject createTeam(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/createTeam");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureState(userData, act);
            JSONObject t = new JSONObject(true);
            t.put("teamId", "team_" + UUID.randomUUID().toString().substring(0, 8));
            t.put("mentorUid", "");
            t.put("serverAddress", "");
            t.put("serverToken", "");
            userData.put("multiV3Team", t);
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("result", 0);
            out.put("team", t);
            return out;
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/joinTeam"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject joinTeam(@RequestHeader(value = "secret", required = false) String secret,
                               @RequestBody(required = false) JSONObject body,
                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/joinTeam");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String teamId = body == null ? "" : body.getString("teamId");
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureState(userData, act);
            JSONObject t = new JSONObject(true);
            t.put("teamId", teamId == null ? "" : teamId);
            t.put("mentorUid", "");
            t.put("serverAddress", "");
            t.put("serverToken", "");
            userData.put("multiV3Team", t);
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("result", 0);
            out.put("team", t);
            return out;
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/startMatch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject startMatch(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/startMatch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject option = body == null ? null : body.getJSONObject("option");
            JSONObject match = ensureObject(state, "match");
            if (option != null) {
                JSONArray modes = option.getJSONArray("modeList");
                match.put("lastModeList", modes == null ? new JSONArray() : modes);
                match.put("lastMentorType", option.getIntValue("mentorType"));
                match.put("lastReverse", option.getIntValue("reverse"));
            }
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(stateDelta(act, new JSONObject(true)));
            out.put("result", 0);
            return out;
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/queryMatch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject queryMatch(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/queryMatch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        int needLeave = body == null ? 0 : body.getIntValue("needLeave");
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureState(userData, act);
            JSONObject out;
            if (needLeave != 0) {
                userDao.setUserData(uid, userData);
                out = okResponse(new JSONObject(true));
                out.put("result", 1);
                out.put("team", teamOf(userData));
                return out;
            }
            out = okResponse(new JSONObject(true));
            out.put("result", 0);
            out.put("team", teamOf(userData));
            return out;
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/guideBattleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject guideBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/guideBattleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            ensureState(userData, act);
            userDao.setUserData(uid, userData);
            return startBattleResponse(new JSONObject(true));
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/guideBattleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject guideBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/guideBattleFinish");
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
            ensureState(userData, actOf(body));
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            out.put("rewards", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject battleStart(@RequestHeader(value = "secret", required = false) String secret,
                                  @RequestBody(required = false) JSONObject body,
                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/battleStart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject scene = ensureObject(state, "scene");
            if (!scene.containsKey("lastMate")) {
                scene.put("lastMate", new JSONArray());
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("scene", scene);
            return startBattleResponse(stateDelta(act, stDelta));
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject battleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/battleFinish");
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
            ensureState(userData, actOf(body));
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(new JSONObject(true));
            JSONObject data = new JSONObject(true);
            data.put("rewards", new JSONArray());
            out.put("data", data);
            return out;
        }
    }

    @PostMapping(value = {"/activity/multiplayerV3/report"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject report(@RequestHeader(value = "secret", required = false) String secret,
                             @RequestBody(required = false) JSONObject body,
                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/report");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        return okResponse(new JSONObject(true));
    }

    @PostMapping(value = {"/activity/multiplayerV3/settleLike"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject settleLike(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/multiplayerV3/settleLike");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final String act = actOf(body);
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureState(userData, act);
            JSONObject collection = ensureObject(state, "collection");
            JSONObject info = ensureObject(collection, "info");
            info.put("likeCnt", info.getIntValue("likeCnt") + 1);
            userDao.setUserData(uid, userData);
            JSONObject colDelta = new JSONObject(true);
            JSONObject infoDelta = new JSONObject(true);
            infoDelta.put("likeCnt", info.getIntValue("likeCnt"));
            colDelta.put("info", infoDelta);
            JSONObject wrap = new JSONObject(true);
            wrap.put("collection", colDelta);
            return okResponse(stateDelta(act, wrap));
        }
    }
}
