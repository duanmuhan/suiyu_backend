-- All matching state for one deployment uses the same Redis hash tag.
local prefix = KEYS[1]
local op, id, arg = ARGV[1], ARGV[2], ARGV[3]
local function session(s) return prefix .. 'session:' .. s end
local function queue(mode) return prefix .. 'queue:' .. mode end
local function inbox(node) return prefix .. 'inbox:' .. node end
local function emit(s, body)
    if string.sub(s, 1, 5) == 'http:' then
        s = redis.call('HGET', session(s), 'socket')
        if not s then return end
    end
    local box = inbox(string.match(s, '^[^:]+'))
    redis.call('RPUSH', box, s .. '|' .. body)
    redis.call('EXPIRE', box, 20)
end

local function remove(s)
    local k = session(s)
    local user = redis.call('HGET', k, 'user')
    if not user then return end
    if redis.call('GET', user) == s then redis.call('DEL', user) end
    redis.call('SREM', queue(redis.call('HGET', k, 'mode')), s)
    redis.call('DEL', k)
end

-- Profiles contain only the fields intended for the other participant.
local function start(s, peer)
    if string.sub(s, 1, 5) == 'http:' and not redis.call('HGET', session(s), 'socket') then return end
    local profile = redis.call('HGET', session(peer), 'profile')
    local role = redis.call('HGET', session(s), 'role')
    local flag = role == 'caller' and 'true' or 'false'
    redis.call('HDEL', session(peer), 'profile')
    emit(s, '{"type":"start","initiator":' .. flag .. ',' .. string.sub(profile, 2))
end

if op == 'count' then
    local counts = {}
    for _, mode in ipairs({'voice', 'video', 'photo'}) do
        local q = queue(mode)
        local n = 0
        for _, member in ipairs(redis.call('SMEMBERS', q)) do
            if redis.call('EXISTS', session(member)) == 1 then n = n + 1
            else redis.call('SREM', q, member) end
        end
        table.insert(counts, tostring(n))
    end
    return counts
end

if op == 'poll' then
    local box = inbox(id)
    local batch = redis.call('LRANGE', box, 0, 31)
    if #batch > 0 then redis.call('LTRIM', box, #batch, -1) end
    return batch
end

-- Refresh exclusions for users already in a queue on any instance.
if op == 'block' or op == 'unblock' then
    local a = redis.call('GET', prefix .. 'user:' .. id)
    local b = redis.call('GET', prefix .. 'user:' .. arg)
    local function update(s, other)
        if not s or redis.call('EXISTS', session(s)) == 0 then return end
        if op == 'block' then redis.call('HSET', session(s), 'skip:' .. other, '1')
        else redis.call('HDEL', session(s), 'skip:' .. other) end
    end
    update(a, arg)
    update(b, id)
    if op == 'block' and a and b and redis.call('HGET', session(a), 'peer') == b then
        emit(a, 'closed')
        emit(b, 'ended')
        remove(a)
        remove(b)
    end
    return 1
end

if op == 'pair' then
    local q = queue(id)
    -- Limit work per tick even after many instances fail simultaneously.
    for i = 1, 64 do
        local a = redis.call('SPOP', q)
        if not a then break end
        if redis.call('EXISTS', session(a)) == 1 then
            local b = redis.call('SPOP', q)
            local uid = redis.call('HGET', session(a), 'uid')
            local other = b and redis.call('HGET', session(b), 'uid')
            if uid and other and (redis.call('HEXISTS', session(a), 'skip:' .. other) == 1
                    or redis.call('HEXISTS', session(b), 'skip:' .. uid) == 1) then
                redis.call('SADD', q, a, b)
                if redis.call('SCARD', q) == 2 then break end
            elseif uid and other then
                redis.call('HSET', session(a), 'peer', b, 'role', 'caller')
                redis.call('HSET', session(b), 'peer', a, 'role', 'callee')
                emit(a, 'caller')
                emit(b, 'callee')
            else
                redis.call('SADD', q, a)
                if not b then break end
            end
        end
    end
    return 1
end

-- HTTP callers are resolved exclusively by the authenticated account.
local http = string.sub(op, 1, 5) == 'http:'
if http then
    op = string.sub(op, 6)
    id = redis.call('GET', prefix .. 'user:' .. id)
    if not id then
        if op == 'ready' then return {} end
        if op == 'status' then return {'IDLE'} end
        if op == 'bind' then return {} end
        return 0
    end
end
local k = session(id)
if op == 'join' then
    local user = prefix .. 'user:' .. ARGV[4]
    if not redis.call('SET', user, id, 'NX', 'EX', 16) then return 0 end
    redis.call('HSET', k, 'user', user, 'mode', arg, 'profile', ARGV[5], 'uid', ARGV[4])
    for i = 6, #ARGV do redis.call('HSET', k, 'skip:' .. ARGV[i], '1') end
    redis.call('EXPIRE', k, 16)
    redis.call('SADD', queue(arg), id)
    redis.call('EXPIRE', queue(arg), 32)
    return 1
end

local user = redis.call('HGET', k, 'user')
if not user or redis.call('GET', user) ~= id then
    if op == 'ready' then return {} end
    if op == 'status' then return {'IDLE'} end
    if op == 'bind' then return {} end
    return 0
end
local peer = redis.call('HGET', k, 'peer')
if peer and redis.call('HGET', session(peer), 'peer') ~= id then
    remove(id)
    if op == 'ready' then return {} end
    if op == 'status' then return {'IDLE'} end
    if op == 'bind' then return {} end
    return -1
end

local started = redis.call('HGET', k, 'started')
if op == 'status' then
    local state = started and 'STARTED' or redis.call('HGET', k, 'ready') and 'CONFIRMED'
        or peer and 'PAIRED' or 'WAITING'
    return {state, redis.call('HGET', k, 'mode')}
elseif op == 'bind' then
    if string.sub(id, 1, 5) ~= 'http:' or redis.call('HSETNX', k, 'socket', arg) ~= 1 then return {} end
    redis.call('EXPIRE', k, 16)
    redis.call('EXPIRE', user, 16)
    if not peer then redis.call('EXPIRE', queue(redis.call('HGET', k, 'mode')), 32) end
    if started then start(id, peer)
    elseif peer then emit(id, redis.call('HGET', k, 'role')) end
    return {id, redis.call('HGET', k, 'mode')}
elseif op == 'cancel' or op == 'leave' then
    if op == 'cancel' and started then return 0 end
    if http then emit(id, 'closed') end
    remove(id)
    if peer then
        emit(peer, 'ended')
        remove(peer)
    end
elseif op == 'ping' then
    redis.call('EXPIRE', k, 16)
    redis.call('EXPIRE', user, 16)
    if not peer then redis.call('EXPIRE', queue(redis.call('HGET', k, 'mode')), 32) end
elseif op == 'ready' then
    if not peer then return {} end
    if started then return {'ok'} end
    redis.call('HSET', k, 'ready', '1')
    local other = session(peer)
    if redis.call('HGET', other, 'ready') then
        redis.call('HSET', k, 'started', '1')
        redis.call('HSET', other, 'started', '1')
        start(id, peer)
        start(peer, id)
        return {redis.call('HGET', k, 'uid'), redis.call('HGET', other, 'uid'), redis.call('HGET', k, 'mode')}
    end
    return {'ok'}
elseif op == 'relay' and peer and redis.call('HGET', k, 'started') then
    emit(peer, arg)
end
return 1
