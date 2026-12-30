class_name RealMap
## Real roads of Bangladesh. Places, their order and the lengths come from public sources
## (see assets/CREDITS.txt); the bends follow the places' approximate coordinates.
## Each route: length in metres, [lat, lon] points, stretches [from_m, kind] and places.
## Kinds: city, ramp, elevated, highway, bridge, airport. Places: [at_m, side, kind, bn, en].

const ORDER := ["airport", "campus", "purbachal", "setu", "bhanga"]

const ROUTES := {
	"airport": {
		"bn": "ফার্মগেট → বিমানবন্দর (এলিভেটেড এক্সপ্রেসওয়ে)", "en": "Farmgate → Airport (Elevated Expressway)", "length": 13200.0,
		"points": [[23.7575, 90.3900], [23.7640, 90.3935], [23.7725, 90.3990], [23.7805, 90.4005], [23.7940, 90.4010], [23.8065, 90.4090], [23.8205, 90.4195], [23.8340, 90.4180], [23.8420, 90.4060], [23.8445, 90.4010]],
		"parts": [[0, "city"], [500, "ramp"], [800, "elevated"], [11900, "ramp"], [12200, "airport"]],
		"places": [
			[60, 0, "sign", "ফার্মগেট", "FARMGATE"],
			[650, 0, "toll", "এলিভেটেড এক্সপ্রেসওয়ে টোল প্লাজা  •  কার ৳৮০", "ELEVATED EXPRESSWAY TOLL  •  CAR Tk 80"],
			[1900, 0, "sign", "তেজগাঁও", "TEJGAON"],
			[4300, 0, "sign", "মহাখালী", "MOHAKHALI"],
			[6000, 0, "sign", "বনানী", "BANANI"],
			[9200, 0, "sign", "কুড়িল", "KURIL"],
			[11300, 0, "sign", "কাওলা  •  বিমানবন্দর", "KAWLA  •  AIRPORT"],
			[12900, -1, "airport", "হযরত শাহজালাল আন্তর্জাতিক বিমানবন্দর", "HAZRAT SHAHJALAL INTERNATIONAL AIRPORT"],
		],
	},
	"campus": {
		"bn": "ক্যাম্পাস ট্যুর (আশকোনা → মেরুল বাড্ডা)", "en": "Campus tour (Ashkona → Merul Badda)", "length": 13800.0,
		"points": [[23.8535, 90.4200], [23.8500, 90.4080], [23.8430, 90.4050], [23.8330, 90.4180], [23.8205, 90.4200], [23.8150, 90.4260], [23.7990, 90.4240], [23.7850, 90.4255], [23.7732, 90.4246]],
		"parts": [[0, "city"]],
		"places": [
			[350, 1, "nub", "নর্দান ইউনিভার্সিটি বাংলাদেশ", "NORTHERN UNIVERSITY BANGLADESH"],
			[2000, -1, "airport", "হযরত শাহজালাল আন্তর্জাতিক বিমানবন্দর", "HAZRAT SHAHJALAL INTERNATIONAL AIRPORT"],
			[4800, 1, "meridien", "লা মেরিডিয়ান ঢাকা", "LE MÉRIDIEN DHAKA"],
			[6600, 0, "sign", "কুড়িল বিশ্বরোড", "KURIL BISHWA ROAD"],
			[8700, 1, "iub", "ইন্ডিপেন্ডেন্ট ইউনিভার্সিটি বাংলাদেশ", "INDEPENDENT UNIVERSITY, BANGLADESH"],
			[11200, 0, "sign", "নতুন বাজার  •  বাড্ডা", "NOTUN BAZAR  •  BADDA"],
			[13550, 1, "brac", "ব্র্যাক বিশ্ববিদ্যালয়", "BRAC UNIVERSITY"],
		],
	},
	"purbachal": {
		"bn": "কুড়িল → পূর্বাচল এক্সপ্রেসওয়ে → গ্রিন ইউনিভার্সিটি", "en": "Kuril → Purbachal Expressway → Green University", "length": 14200.0,
		"points": [[23.8205, 90.4200], [23.8260, 90.4420], [23.8330, 90.4700], [23.8370, 90.5000], [23.8385, 90.5300], [23.8300, 90.5450]],
		"parts": [[0, "city"], [700, "highway"], [13200, "city"]],
		"places": [
			[60, 0, "sign", "কুড়িল বিশ্বরোড", "KURIL BISHWA ROAD"],
			[1000, 0, "sign", "পূর্বাচল ৩০০ ফুট এক্সপ্রেসওয়ে", "PURBACHAL 300 FEET EXPRESSWAY"],
			[6500, 0, "sign", "বালু নদী", "BALU RIVER"],
			[12500, 0, "sign", "কাঞ্চন", "KANCHAN"],
			[13900, 1, "green", "গ্রিন ইউনিভার্সিটি অব বাংলাদেশ", "GREEN UNIVERSITY OF BANGLADESH"],
		],
	},
	"setu": {
		"bn": "পদ্মা সেতু (মাওয়া → জাজিরা)", "en": "Padma Bridge (Mawa → Jajira)", "length": 10150.0,
		"points": [[23.4900, 90.2600], [23.4750, 90.2580], [23.4600, 90.2600], [23.4443, 90.2610], [23.4250, 90.2680], [23.4050, 90.2700]],
		"parts": [[0, "highway"], [2300, "bridge"], [8450, "highway"]],
		"places": [
			[60, 0, "sign", "মাওয়া", "MAWA"],
			[1600, 0, "toll", "পদ্মা সেতু টোল প্লাজা (মাওয়া)  •  কার ৳৭৫০", "PADMA BRIDGE TOLL, MAWA  •  CAR Tk 750"],
			[2300, 0, "sign", "পদ্মা বহুমুখী সেতু  •  ৬.১৫ কিমি", "PADMA MULTIPURPOSE BRIDGE  •  6.15 km"],
			[9800, 0, "sign", "জাজিরা", "JAJIRA"],
		],
	},
	"bhanga": {
		"bn": "ঢাকা → পদ্মা সেতু → ভাঙ্গা (এক্সপ্রেসওয়ে ৫৫+ কিমি)", "en": "Dhaka → Padma Bridge → Bhanga (expressway 55+ km)", "length": 61150.0,
		"points": [[23.7100, 90.4340], [23.6700, 90.4100], [23.6000, 90.3850], [23.5400, 90.3300], [23.4750, 90.2600], [23.4443, 90.2610], [23.4050, 90.2700], [23.3900, 90.1800], [23.3850, 89.9800]],
		"parts": [[0, "city"], [900, "highway"], [34900, "bridge"], [41050, "highway"], [60500, "city"]],
		"places": [
			[60, 0, "sign", "যাত্রাবাড়ী", "JATRABARI"],
			[1200, 0, "sign", "ঢাকা–মাওয়া–ভাঙ্গা এক্সপ্রেসওয়ে", "DHAKA–MAWA–BHANGA EXPRESSWAY"],
			[34300, 0, "toll", "পদ্মা সেতু টোল প্লাজা (মাওয়া)  •  কার ৳৭৫০", "PADMA BRIDGE TOLL, MAWA  •  CAR Tk 750"],
			[34900, 0, "sign", "পদ্মা বহুমুখী সেতু  •  ৬.১৫ কিমি", "PADMA MULTIPURPOSE BRIDGE  •  6.15 km"],
			[41800, 0, "sign", "জাজিরা", "JAJIRA"],
			[60800, 0, "sign", "ভাঙ্গা", "BHANGA"],
		],
	},
}

static func get_route(id: String) -> Dictionary:
	return ROUTES[id]

static func title(id: String) -> String:
	return Lang.t(ROUTES[id].bn, ROUTES[id].en)

## Evenly spaced headings along a smoothed line through the points, stretched to the real length.
static func headings(def: Dictionary, step: float) -> PackedFloat32Array:
	var pts := PackedVector2Array()
	for p in def.points:
		# east is -x so that a turn east is a right turn in the game's frame (heading 0 = north)
		pts.append(Vector2(-(p[1] - def.points[0][1]) * 101900.0, (p[0] - def.points[0][0]) * 111000.0))
	var curve := Curve2D.new()
	for i in pts.size():
		var tan := (pts[mini(i + 1, pts.size() - 1)] - pts[maxi(i - 1, 0)]) / 6.0
		curve.add_point(pts[i], -tan, tan)
	var total := curve.get_baked_length()
	var count := int(def.length / step) + 2
	var out := PackedFloat32Array()
	var last := 0.0
	for i in count:
		var at := total * i / count
		var d := curve.sample_baked(minf(at + total / count, total)) - curve.sample_baked(at)
		if d.length_squared() > 0.0001:
			var h := atan2(d.x, d.y)
			last = h if i == 0 else last + wrapf(h - last, -PI, PI)
		out.append(last)
	return out
