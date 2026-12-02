const http = require("http");
const fs = require("fs");
const path = require("path");
const { execFile } = require("child_process");

const PORT = 4747;
const ADB = process.env.ADB || "C:\\Users\\vn\\dependencies\\android-sdk\\platform-tools\\adb.exe";
// Mirrors PREFERENCE_BROADCAST and PANEL_BROADCAST in BubbleService.kt.
const PREFERENCE_BROADCAST = "com.v.island.SET_PREFERENCE";
const PANEL_BROADCAST = "com.v.island.TOGGLE_STATUS_PANEL";
// Mirrors LAYOUT_BROADCAST and LAYOUT_FILE in BubbleService.kt.
const LAYOUT_BROADCAST = "com.v.island.DUMP_LAYOUT";
const LAYOUT_FILE = "layout.json";
const LAYOUT_WAIT = 250;
const PREFERENCES = path.join(__dirname, "..", "..", "app", "src", "main", "java", "com", "v", "island", "Preferences.kt");

function adb(argumentsList) {
    return new Promise((resolve, reject) => {
        execFile(ADB, argumentsList, { timeout: 8000 }, (error, output, errorOutput) => {
            if (error) reject(new Error(errorOutput || error.message));
            else resolve(output);
        });
    });
}

const pending = new Map();
let isSending = false;

async function flush() {
    if (isSending) return;
    isSending = true;
    while (pending.size > 0) {
        const [key, value] = pending.entries().next().value;
        pending.delete(key);
        try {
            await adb(["shell", "am", "broadcast", "-a", PREFERENCE_BROADCAST, "--es", "key", key, "--ei", "value", String(value)]);
        } catch (error) {
            console.error(`${key}=${value}: ${error.message}`);
        }
    }
    isSending = false;
}

async function readPhoneShifts() {
    const xml = await adb(["shell", "run-as", "com.v.island", "cat", "shared_prefs/island.xml"]);
    const shifts = {};
    for (const match of xml.matchAll(/<int name="((?:shift|size)\w+)" value="(-?\d+)"/g)) shifts[match[1]] = Number(match[2]);
    return shifts;
}

function readDefaults() {
    const source = fs.readFileSync(PREFERENCES, "utf8");
    const keys = {};
    for (const match of source.matchAll(/const val (\w+) = "((?:shift|size)\w+)"/g)) keys[match[1]] = match[2];
    const defaults = {};
    for (const match of source.matchAll(/^\s+(\w+) to (-?\d+)/gm)) if (keys[match[1]]) defaults[keys[match[1]]] = Number(match[2]);
    return { source, keys, defaults };
}

async function readShifts() {
    const { defaults } = readDefaults();
    return { values: { ...defaults, ...(await readPhoneShifts()) }, defaults };
}

// Values set from this page lived only in the phone's preferences, so a reinstall that wiped the app's data lost every one of them; saving writes them into Preferences.kt's defaults.
async function saveDefaults() {
    const phone = await readPhoneShifts();
    let { source, keys } = readDefaults();
    const saved = {};
    for (const [constant, key] of Object.entries(keys)) {
        if (!(key in phone)) continue;
        source = source.replace(new RegExp(`^(\\s+${constant} to )-?\\d+`, "m"), `$1${phone[key]}`);
        saved[key] = phone[key];
    }
    fs.writeFileSync(PREFERENCES, source);
    return saved;
}

async function readLayout() {
    await adb(["shell", "am", "broadcast", "-a", LAYOUT_BROADCAST]);
    await new Promise((resolve) => setTimeout(resolve, LAYOUT_WAIT));
    return JSON.parse(await adb(["shell", "run-as", "com.v.island", "cat", `files/${LAYOUT_FILE}`]));
}

function body(request) {
    return new Promise((resolve) => {
        let text = "";
        request.on("data", (chunk) => (text += chunk));
        request.on("end", () => resolve(text ? JSON.parse(text) : {}));
    });
}

function reply(response, status, data) {
    response.writeHead(status, { "Content-Type": "application/json" });
    response.end(JSON.stringify(data));
}

http.createServer(async (request, response) => {
    try {
        if (request.method === "GET" && request.url === "/") {
            response.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
            response.end(fs.readFileSync(path.join(__dirname, "index.html")));
        } else if (request.method === "GET" && request.url === "/shifts") {
            reply(response, 200, await readShifts());
        } else if (request.method === "GET" && request.url === "/layout") {
            reply(response, 200, await readLayout());
        } else if (request.method === "POST" && request.url === "/set") {
            const { key, value } = await body(request);
            if (!/^(shift|size)\w+$/.test(key) || !Number.isInteger(value)) return reply(response, 400, { error: "bad key or value" });
            pending.set(key, value);
            flush();
            reply(response, 200, { ok: true });
        } else if (request.method === "POST" && request.url === "/save") {
            reply(response, 200, await saveDefaults());
        } else if (request.method === "POST" && request.url === "/dashboard") {
            await adb(["shell", "am", "broadcast", "-a", PANEL_BROADCAST]);
            reply(response, 200, { ok: true });
        } else reply(response, 404, { error: "not found" });
    } catch (error) {
        reply(response, 500, { error: error.message });
    }
}).listen(PORT, "127.0.0.1", () => console.log(`Dashboard layout on http://localhost:${PORT}`));
