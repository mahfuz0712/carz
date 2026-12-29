class_name Data
## Cars, cities and roads. All names and designs of cars and shops are invented.

# id, name, top m/s, accel, brake, grip, nitro, paint, trim, price, level
const CARS := [
	["vector", "VECTOR", 72, 17, 34, 12.0, 1.20, "1565c0", "101418", 0, 1],
	["kite", "KITE RS", 73, 19, 33, 12.6, 1.20, "b71c1c", "141414", 5, 2],
	["brute", "BRUTE V8", 76, 18, 30, 10.4, 1.24, "d96a00", "141414", 10, 3],
	["mule", "MULE 4X4", 74, 17, 40, 11.0, 1.26, "2e6b34", "c8c8c8", 15, 4],
	["retro", "DELTA 85", 77, 19, 33, 11.6, 1.20, "00838f", "d35b32", 20, 6],
	["bolt", "BOLT", 78, 22, 32, 11.4, 1.20, "283593", "e0b400", 30, 7],
	["ronin", "RONIN GT", 80, 19, 35, 12.2, 1.22, "5e1a78", "1a1a1a", 40, 9],
	["warden", "WARDEN", 82, 20, 34, 11.0, 1.25, "1c252a", "a32a28", 50, 11],
	["viper", "SABLE S", 83, 22, 36, 12.6, 1.20, "e8b800", "151515", 65, 13],
	["atlas", "ATLAS HD", 81, 20, 44, 11.4, 1.30, "6d4c41", "b08a58", 80, 14],
	["phantom", "PHANTOM", 86, 20, 34, 11.6, 1.20, "dfe3e6", "0d3b73", 100, 16],
	["spectre", "SPECTRE X", 87, 22, 37, 12.4, 1.22, "00695c", "1b1b1b", 130, 18],
	["fury", "FURY R", 89, 23, 38, 12.8, 1.22, "a81818", "e8e8e8", 160, 20],
	["titan", "TITAN", 90, 22, 42, 11.8, 1.30, "455a64", "c89200", 200, 22],
	["nova", "NOVA H1", 93, 25, 40, 13.0, 1.22, "d8430e", "f0f0f0", 250, 23],
	["zenith", "ZENITH ZERO", 96, 26, 42, 13.4, 1.24, "b0104e", "c9a13a", 300, 25],
]

# key: [Bangla, English, biome, size]  biome: plain, hill, tea, sea, river, mango
const CITIES := {
	"dhaka": ["ঢাকা", "DHAKA", "plain", 3],
	"narayanganj": ["নারায়ণগঞ্জ", "NARAYANGANJ", "river", 2],
	"gazipur": ["গাজীপুর", "GAZIPUR", "plain", 2],
	"mymensingh": ["ময়মনসিংহ", "MYMENSINGH", "river", 2],
	"tangail": ["টাঙ্গাইল", "TANGAIL", "plain", 1],
	"sirajganj": ["সিরাজগঞ্জ", "SIRAJGANJ", "river", 1],
	"bogura": ["বগুড়া", "BOGURA", "plain", 2],
	"rangpur": ["রংপুর", "RANGPUR", "plain", 2],
	"dinajpur": ["দিনাজপুর", "DINAJPUR", "mango", 1],
	"rajshahi": ["রাজশাহী", "RAJSHAHI", "mango", 2],
	"pabna": ["পাবনা", "PABNA", "plain", 1],
	"kushtia": ["কুষ্টিয়া", "KUSHTIA", "plain", 1],
	"jashore": ["যশোর", "JASHORE", "plain", 2],
	"khulna": ["খুলনা", "KHULNA", "river", 2],
	"barishal": ["বরিশাল", "BARISHAL", "river", 2],
	"faridpur": ["ফরিদপুর", "FARIDPUR", "river", 1],
	"cumilla": ["কুমিল্লা", "CUMILLA", "plain", 2],
	"feni": ["ফেনী", "FENI", "plain", 1],
	"noakhali": ["নোয়াখালী", "NOAKHALI", "river", 1],
	"chattogram": ["চট্টগ্রাম", "CHATTOGRAM", "hill", 3],
	"coxsbazar": ["কক্সবাজার", "COX'S BAZAR", "sea", 2],
	"bandarban": ["বান্দরবান", "BANDARBAN", "hill", 1],
	"brahmanbaria": ["ব্রাহ্মণবাড়িয়া", "BRAHMANBARIA", "plain", 1],
	"sylhet": ["সিলেট", "SYLHET", "tea", 2],
}

# from, to, road km
const ROADS := [
	["dhaka", "narayanganj", 20], ["dhaka", "gazipur", 35], ["dhaka", "cumilla", 97], ["dhaka", "brahmanbaria", 110],
	["dhaka", "faridpur", 130], ["gazipur", "mymensingh", 85], ["gazipur", "tangail", 70], ["tangail", "sirajganj", 75],
	["sirajganj", "bogura", 70], ["sirajganj", "pabna", 70], ["bogura", "rangpur", 105], ["rangpur", "dinajpur", 76],
	["bogura", "rajshahi", 110], ["rajshahi", "pabna", 105], ["pabna", "kushtia", 45], ["kushtia", "jashore", 100],
	["jashore", "khulna", 60], ["khulna", "barishal", 110], ["barishal", "faridpur", 120], ["faridpur", "jashore", 100],
	["cumilla", "feni", 65], ["feni", "noakhali", 40], ["feni", "chattogram", 90], ["chattogram", "coxsbazar", 150],
	["chattogram", "bandarban", 75], ["bandarban", "coxsbazar", 110], ["cumilla", "brahmanbaria", 70],
	["brahmanbaria", "sylhet", 150], ["sylhet", "mymensingh", 190], ["narayanganj", "cumilla", 85],
]

static func neighbours(city: String) -> Array:
	var out := []
	for r in ROADS:
		if r[0] == city: out.append([r[1], r[2]])
		elif r[1] == city: out.append([r[0], r[2]])
	return out

static func road_km(a: String, b: String) -> int:
	for n in neighbours(a):
		if n[0] == b: return n[1]
	return 80

static func car(id: String) -> Array:
	for c in CARS:
		if c[0] == id: return c
	return CARS[0]

static func bn_number(n: int) -> String:
	var out := ""
	for ch in str(n):
		out += "০১২৩৪৫৬৭৮৯"[int(ch)] if ch >= "0" and ch <= "9" else ch
	return out
