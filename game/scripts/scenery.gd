class_name Scenery
## Buildings, shops, trees and landmarks, written into a chunk's mesh.

const SHOPS := [
	["মায়ের দোয়া স্টোর", "মুদি ও কনফেকশনারি", "1d5c34", "grocery"],
	["বিসমিল্লাহ বিরিয়ানি ঘর", "কাচ্চি • তেহারি • বোরহানি", "8e1b14", "food"],
	["রূপসী ফ্যাশন", "শাড়ি • থ্রি-পিস • পাঞ্জাবি", "6b1b66", "cloth"],
	["নিউ সেবা ফার্মেসী", "সকল প্রকার ঔষধ", "0e6e74", "pharmacy"],
	["ভাই ভাই ইলেকট্রনিক্স", "ফ্যান • লাইট • টিভি", "143a8a", "electronics"],
	["মিষ্টি মুখ", "মিষ্টান্ন ভান্ডার ও দই", "a4520c", "food"],
	["শাপলা টেলিকম", "মোবাইল সার্ভিসিং ও রিচার্জ", "0b4f9c", "electronics"],
	["সততা হার্ডওয়্যার", "রং • পাইপ • স্যানিটারি", "4a3f2a", "grocery"],
	["রংধনু লাইব্রেরি", "বই ও স্টেশনারি", "22614f", "pharmacy"],
	["আল-আমিন টেইলার্স", "যত্ন সহকারে সেলাই", "3b2f6b", "cloth"],
	["সবুজ ফল ভান্ডার", "দেশি ও বিদেশি ফল", "2f6b16", "fruit"],
	["পদ্মা হোটেল অ্যান্ড রেস্টুরেন্ট", "ভাত • মাছ • ভর্তা", "7a2410", "food"],
]
const GOODS := ["d32f2f", "1976d2", "fbc02d", "388e3c", "f57c00", "7b1fa2", "eceff1", "00897b", "c2185b", "5d4037"]
const WALLS := ["e8e0d0", "d9c7a8", "c9d6d8", "e3b9a0", "f2ede4", "bfc9b3", "d8b25e", "c4796a", "a9bccd", "efe6c8"]

static func pick(rng: RandomNumberGenerator, list: Array):
	return list[rng.randi() % list.size()]

static func label(parent: Node3D, t: Transform3D, pos: Vector3, text: String, height: float, col: Color, far := 110.0, width := 0.0) -> void:
	var l := Label3D.new()
	l.text = text
	l.font = load("res://assets/font/HindSiliguri-Bold.ttf")
	l.font_size = 72
	l.pixel_size = height / 72.0
	if width > 0.0:
		var w: float = l.font.get_string_size(text, HORIZONTAL_ALIGNMENT_LEFT, -1, 72).x * l.pixel_size
		if w > width:
			l.pixel_size *= width / w
	l.modulate = col
	l.outline_size = 10
	l.outline_modulate = Color(0, 0, 0, 0.45)
	l.transform = t * Transform3D(Basis.IDENTITY, pos)
	l.double_sided = false
	l.visibility_range_end = far
	parent.add_child(l)

## Vertical panel in the local frame, facing +Z.
static func panel(mb: MB, mat: String, t: Transform3D, x0: float, x1: float, y0: float, y1: float, z: float, col := Color.WHITE, uv := Rect2(0, 0, 1, 1)) -> void:
	mb.quad(mat, t * Vector3(x0, y0, z), t * Vector3(x1, y0, z), t * Vector3(x1, y1, z), t * Vector3(x0, y1, z), col, uv)

static func _goods(mb: MB, t: Transform3D, rng: RandomNumberGenerator, kind: String, x0: float, x1: float) -> void:
	var u := rng.randf()
	if kind == "cloth":
		var x := x0 + 0.15
		while x < x1 - 0.4:
			panel(mb, "plain", t, x, x + 0.34, 0.9 + rng.randf() * 0.2, 2.5, -2.6 - rng.randf() * 0.2, Color(pick(rng, GOODS)))
			x += 0.4
		return
	var tint := Color.WHITE
	if kind == "pharmacy":
		tint = Color(0.92, 0.98, 1.0)
	panel(mb, "goods", t, x0, x1, 0.15, 2.95, -2.9, tint, Rect2(u, 0, (x1 - x0) / 2.6, 1.1))
	# glass-fronted display counter
	var cx := (x0 + x1) * 0.5
	mb.box("plain", t, Vector3(cx, 0.3, -0.55), Vector3((x1 - x0) * 0.82, 0.5, 0.55), Color("7a5a3a"))
	panel(mb, "goods", t, x0 + (x1 - x0) * 0.09, x1 - (x1 - x0) * 0.09, 0.55, 1.05, -0.3, Color.WHITE, Rect2(u, 0.33, (x1 - x0) / 2.4, 0.34))
	mb.box("metal", t, Vector3(cx, 1.08, -0.55), Vector3((x1 - x0) * 0.84, 0.05, 0.6), Color("d5d8da"))
	if kind == "fruit":
		for i in 3:
			var fx := x0 + 0.4 + i * (x1 - x0 - 0.8) / 2.0
			mb.box("plain", t, Vector3(fx, 0.45, 0.1), Vector3(0.7, 0.35, 0.55), Color("8a6239"))
			var col := Color(pick(rng, ["e8a317", "c62828", "7cb342", "f57c00"]))
			for k in 9:
				mb.cylinder("gloss", t, Vector3(fx - 0.22 + (k % 3) * 0.22, 0.6, -0.07 + (k / 3) * 0.17), 0.1, 0.15, col, 6, 0.05)
	elif kind == "food":
		for i in 3:
			var fx := x0 + 0.55 + i * 0.55
			mb.cylinder("metal", t, Vector3(fx, 1.1, -0.55), 0.22, 0.28, Color("c9c9c9"), 10, 0.25)
			mb.cylinder("metal", t, Vector3(fx, 1.38, -0.55), 0.26, 0.04, Color("a8a8a8"), 10)

## A shop house: open shops with goods below, flats or offices above. Front faces local +Z.
static func building(parent: Node3D, mb: MB, t: Transform3D, w: float, floors: int, rng: RandomNumberGenerator, near: bool) -> void:
	var depth := 9.0
	var wall := Color(pick(rng, WALLS))
	var h := w * 0.5
	var glass_tower := floors >= 7 and rng.randf() < 0.45
	# ground floor shell
	var count := maxi(1, int(round(w / 4.2)))
	var sw := w / count
	panel(mb, "plaster", t, -h, h, 0.0, 3.5, -3.2, wall.darkened(0.35), Rect2(0, 0, w / 3.0, 1.2))
	mb.box("concrete", t, Vector3(0, 0.08, -1.55), Vector3(w, 0.16, 3.3), Color("cfcac0"))
	mb.box("concrete", t, Vector3(0, 3.55, -1.6), Vector3(w, 0.2, 3.5), wall, 2.0, true)
	for i in count + 1:
		mb.box("plaster", t, Vector3(-h + i * sw, 1.8, -1.6), Vector3(0.24, 3.4, 3.3), wall.darkened(0.1))
	for i in count:
		var x0 := -h + i * sw + 0.14
		var x1 := x0 + sw - 0.28
		var shop: Array = pick(rng, SHOPS)
		var theme := Color(shop[2])
		var closed := rng.randf() < 0.24
		if closed:
			panel(mb, "shutter", t, x0, x1, 0.16, 3.0, -0.12, Color(pick(rng, ["1c7f86", "1f5fa8", "8d9498", "2f7d4f", "a8442e"])), Rect2(0, 0, 1, 1.4))
		else:
			_goods(mb, t, rng, shop[3], x0, x1)
		mb.box("glow", t, Vector3((x0 + x1) * 0.5, 3.4, -1.4), Vector3(1.2, 0.05, 0.14), Color.WHITE)
		if near and not closed and rng.randf() < 0.3:
			var keeper := People.make(rng.randi(), false, 55.0)
			keeper.transform = t * Transform3D(Basis.IDENTITY, Vector3((x0 + x1) * 0.5 - 0.3, 0.16, -1.5))
			parent.add_child(keeper)
		mb.box("plaster", t, Vector3((x0 + x1) * 0.5, 0.08, 0.35), Vector3(sw - 0.3, 0.16, 0.6), Color("d8d4ca"))
		# awning and signboard
		var awn := theme.lightened(0.1)
		mb.quad("tin" if rng.randf() < 0.4 else "plain", t * Vector3(x0, 2.75, 1.1), t * Vector3(x1, 2.75, 1.1), t * Vector3(x1, 3.3, 0.05), t * Vector3(x0, 3.3, 0.05), awn)
		var cx := (x0 + x1) * 0.5
		mb.box("gloss", t, Vector3(cx, 3.95, 0.07), Vector3(sw - 0.12, 0.98, 0.1), theme, 2.0, true)
		label(parent, t, Vector3(cx, 4.12, 0.14), shop[0], 0.44, Color("fff8e1"), 110.0, sw - 0.35)
		label(parent, t, Vector3(cx, 3.68, 0.14), shop[1], 0.25, Color("ffe082"), 38.0, sw - 0.35)
	# upper floors
	var mat: String = pick(rng, ["facade_a", "facade_b", "facade_c"])
	var bays := maxi(1, int(round(w / 3.1)))
	var bw := w / bays
	var top := 3.5 + floors * 3.0
	if not glass_tower and floors <= 6 and rng.randf() < 0.16:
		_unfinished(mb, t, w, floors, bays)
		floors = 0
	var frame := Color(pick(rng, ["b3261e", "2a5f9e", "e8e4da", "8a8f94"]))
	if floors > 0 and not glass_tower and rng.randf() < 0.45:
		for b in bays + 1:
			mb.box("plaster", t, Vector3(-h + b * bw, 3.5 + floors * 1.5, 0.06), Vector3(0.2, floors * 3.0 + 0.7, 0.16), frame)
	var skin := "brick" if not glass_tower and rng.randf() < 0.14 else "plaster"
	for f in floors:
		var y := 3.5 + f * 3.0
		if glass_tower:
			panel(mb, "glass", t, -h, h, y, y + 3.0, -0.02, Color.WHITE, Rect2(0, 0, w / 4.0, 0.75))
			continue
		for b in bays:
			var x0 := -h + b * bw
			panel(mb, mat, t, x0, x0 + bw, y + (1.1 if f == 0 else 0.0), y + 3.0, 0.0, wall, Rect2(0, 0, 1, 0.63 if f == 0 else 1.0))
		if f == 0:
			panel(mb, "plaster", t, -h, h, y, y + 1.1, 0.0, wall, Rect2(0, 0, w / 3.0, 0.4))
		elif rng.randf() < 0.45:
			mb.box("concrete", t, Vector3(0, y + 0.02, 0.4), Vector3(w - 0.3, 0.14, 0.8), wall.darkened(0.15), 2.0, true)
			mb.box("metal", t, Vector3(0, y + 1.0, 0.76), Vector3(w - 0.3, 0.06, 0.05), Color("3a3a3a"))
			var x := -h + 0.2
			while x < h - 0.1:
				mb.box("metal", t, Vector3(x, y + 0.52, 0.76), Vector3(0.035, 0.95, 0.035), Color("3a3a3a"))
				x += 0.45
			if rng.randf() < 0.6:
				for i in 3:
					var cx := rng.randf_range(-h + 0.5, h - 0.8)
					panel(mb, "plain", t, cx, cx + 0.5, y + 0.3, y + 1.0, 0.82, Color(pick(rng, GOODS)))
		if rng.randf() < 0.5:
			mb.box("plain", t, Vector3(rng.randf_range(-h + 0.6, h - 0.6), y + 2.6, 0.18), Vector3(0.8, 0.3, 0.3), Color("e4e6e8"), 1.0, true)
	for side in [-1.0, 1.0]:
		var st := t * Transform3D(Basis(Vector3.UP, side * PI / 2), Vector3(side * h, 0, -depth * 0.5))
		panel(mb, skin, st, -depth * 0.5, depth * 0.5, 3.5, top, 0.0, wall.darkened(0.08), Rect2(0, 0, depth / 3.0, (top - 3.5) / 3.0))
		panel(mb, "plaster", st, -depth * 0.5, depth * 0.5 - 3.3, 0.0, 3.5, 0.0, wall.darkened(0.2), Rect2(0, 0, 2, 1.2))
	var bt := t * Transform3D(Basis(Vector3.UP, PI), Vector3(0, 0, -depth))
	panel(mb, skin, bt, -h, h, 0.0, top, 0.0, wall.darkened(0.15), Rect2(0, 0, w / 3.0, top / 3.0))
	mb.box("concrete", t, Vector3(0, top + 0.05, -depth * 0.5), Vector3(w, 0.1, depth), Color("9d978c"))
	for z in [0.0, -depth]:
		mb.box("plaster", t, Vector3(0, top + 0.45, z), Vector3(w + 0.1, 0.9, 0.18), wall)
	mb.cylinder("gloss", t, Vector3(rng.randf_range(-h + 1.0, h - 1.0), top + 0.1, -depth * 0.6), 0.7, 1.4, Color(pick(rng, ["1e88e5", "212121", "eceff1"])), 10)
	# upright signboard
	if rng.randf() < 0.2:
		mb.box("gloss", t, Vector3(h - 0.5, 5.6, 0.55), Vector3(0.12, 2.6, 0.9), Color(pick(rng, GOODS)), 2.0, true)

## Concrete frame with brick infill and empty window holes, still being built.
static func _unfinished(mb: MB, t: Transform3D, w: float, floors: int, bays: int) -> void:
	var h := w * 0.5
	var bw := w / bays
	for f in floors:
		var y := 3.5 + f * 3.0
		panel(mb, "brick", t, -h, h, y, y + 3.0, -0.08, Color.WHITE, Rect2(0, 0, w / 2.0, 1.5))
		mb.box("concrete", t, Vector3(0, y + 2.9, 0.0), Vector3(w, 0.22, 0.2), Color("b8b4ab"), 2.0, true)
		for b in bays:
			var x := -h + b * bw + bw * 0.5
			panel(mb, "plain", t, x - 0.6, x + 0.6, y + 0.9, y + 2.3, -0.05, Color("101114"))
	for b in bays + 1:
		mb.box("concrete", t, Vector3(-h + b * bw, 3.5 + floors * 1.5 + 0.5, -0.02), Vector3(0.24, floors * 3.0 + 1.0, 0.24), Color("b8b4ab"))

static func _card(mb: MB, mat: String, centre: Vector3, right: Vector3, up: Vector3, col: Color) -> void:
	mb.quad(mat, centre - right - up, centre + right - up, centre + right + up, centre - right + up, col)

static func tree(mb: MB, pos: Vector3, rng: RandomNumberGenerator, mat := "leaves") -> void:
	var trunk := rng.randf_range(2.6, 3.8)
	mb.cylinder("bark", Transform3D.IDENTITY, pos, 0.24, trunk, Color("cfc6b8"), 7, 0.16)
	var centre := pos + Vector3(0, trunk + 1.5, 0)
	var spread := rng.randf_range(1.8, 2.6)
	for i in 4:
		var a := rng.randf() * TAU
		mb.beam("bark", pos + Vector3(0, trunk - 0.3, 0), centre + Vector3(cos(a), rng.randf() - 0.3, sin(a)) * spread * 0.7, 0.12, Color("bfb4a4"))
	for i in 26:
		var off := Vector3(rng.randf_range(-1, 1), rng.randf_range(-0.55, 0.7), rng.randf_range(-1, 1)) * spread * 0.85
		var a := rng.randf() * TAU
		var tilt := rng.randf_range(-0.9, 0.9)
		var right := Vector3(cos(a), 0, sin(a)) * spread * 0.56
		var up := Vector3(-sin(a) * sin(tilt), cos(tilt), cos(a) * sin(tilt)) * spread * 0.56
		var shade := 0.72 + 0.28 * clampf(off.y / spread + 0.6, 0.0, 1.0)
		_card(mb, mat, centre + off, right, up, Color(shade, shade, shade))

static func palm(mb: MB, pos: Vector3, rng: RandomNumberGenerator) -> void:
	var height := rng.randf_range(6.0, 9.0)
	var lean := Vector3(rng.randf_range(-1, 1), 0, rng.randf_range(-1, 1))
	var last := pos
	for i in range(1, 6):
		var k := i / 5.0
		var p := pos + Vector3(0, height * k, 0) + lean * k * k
		mb.beam("bark", last, p, 0.34 - k * 0.1, Color("d6ccbc"))
		last = p
	for i in 9:
		var a := TAU * i / 9.0 + rng.randf() * 0.3
		var out := Vector3(cos(a), 0, sin(a))
		var side := Vector3(-out.z, 0, out.x) * 0.75
		var mid := last + out * 1.7 + Vector3(0, 0.7, 0)
		var tip := last + out * 3.4 + Vector3(0, -0.5 - rng.randf() * 0.5, 0)
		mb.quad("palm", last - side, last + side, mid + side, mid - side, Color.WHITE, Rect2(0, 0.5, 1, 0.5))
		mb.quad("palm", mid - side, mid + side, tip + side, tip - side, Color.WHITE, Rect2(0, 0.0, 1, 0.5))

static func bush(mb: MB, pos: Vector3, size: float, rng: RandomNumberGenerator, mat := "leaves") -> void:
	var a := rng.randf() * TAU
	for i in 3:
		var right := Vector3(cos(a + i * PI / 3), 0, sin(a + i * PI / 3)) * size
		_card(mb, mat, pos + Vector3(0, size * 0.55, 0), right, Vector3(0, size * 0.65, 0), Color.WHITE)
	_card(mb, mat, pos + Vector3(0, size * 0.9, 0), Vector3(size, 0, 0), Vector3(0, 0, -size), Color.WHITE)

## A village home: brick or tin walls under a pitched tin roof. Front faces local +Z.
static func house(mb: MB, t: Transform3D, rng: RandomNumberGenerator) -> void:
	var w := rng.randf_range(5.0, 8.0)
	var d := 4.5
	var h := w * 0.5
	var mat: String = pick(rng, ["brick", "plaster", "tin"])
	var col := Color(pick(rng, WALLS)) if mat == "plaster" else Color.WHITE
	mb.box(mat, t, Vector3(0, 1.4, -d * 0.5), Vector3(w, 2.8, d), col)
	mb.box("plain", t, Vector3(-w * 0.18, 1.05, 0.02), Vector3(1.0, 2.1, 0.06), Color(pick(rng, ["2e5d7a", "5a3b22", "2f6b45"])))
	mb.box("plain", t, Vector3(w * 0.24, 1.6, 0.02), Vector3(1.1, 0.9, 0.06), Color("232b33"))
	var roof := Color(pick(rng, ["ffffff", "c8664a", "8fb0c4"]))
	var ridge := 4.3
	var uv := Rect2(0, 0, (w + 0.8) / 2.0, 1.6)
	mb.quad("tin", t * Vector3(-h - 0.4, 2.65, 0.7), t * Vector3(h + 0.4, 2.65, 0.7), t * Vector3(h + 0.4, ridge, -d * 0.5), t * Vector3(-h - 0.4, ridge, -d * 0.5), roof, uv)
	mb.quad("tin", t * Vector3(h + 0.4, 2.65, -d - 0.7), t * Vector3(-h - 0.4, 2.65, -d - 0.7), t * Vector3(-h - 0.4, ridge, -d * 0.5), t * Vector3(h + 0.4, ridge, -d * 0.5), roof, uv)
	for s in [-1.0, 1.0]:
		var a := t * Vector3(s * h, 2.8, 0 if s > 0 else -d)
		var b := t * Vector3(s * h, 2.8, -d if s > 0 else 0)
		var c := t * Vector3(s * h, ridge - 0.1, -d * 0.5)
		mb.quad("tin", a, b, c, c, Color("c0c6cc"))

static func tea_stall(parent: Node3D, mb: MB, t: Transform3D, rng: RandomNumberGenerator) -> void:
	for x in [-1.8, 1.8]:
		for z in [0.0, -2.4]:
			mb.box("bark", t, Vector3(x, 1.25, z), Vector3(0.12, 2.5, 0.12))
	mb.quad("tin", t * Vector3(-2.2, 2.35, 0.8), t * Vector3(2.2, 2.35, 0.8), t * Vector3(2.2, 2.9, -2.8), t * Vector3(-2.2, 2.9, -2.8), Color.WHITE, Rect2(0, 0, 2, 2))
	mb.box("plain", t, Vector3(0, 0.55, -0.6), Vector3(3.0, 1.1, 0.7), Color("6b4a2b"))
	for i in 7:
		mb.cylinder("gloss", t, Vector3(-1.2 + i * 0.4, 1.1, -0.55), 0.12, 0.28, Color(pick(rng, GOODS)), 8)
	mb.cylinder("metal", t, Vector3(1.25, 1.1, -0.7), 0.16, 0.3, Color("d0d0d0"), 10, 0.1)
	mb.box("plain", t, Vector3(0, 0.45, 1.5), Vector3(2.6, 0.08, 0.4), Color("6b4a2b"))
	for x in [-1.1, 1.1]:
		mb.box("plain", t, Vector3(x, 0.22, 1.5), Vector3(0.1, 0.45, 0.35), Color("6b4a2b"))
	mb.box("gloss", t, Vector3(0, 3.05, 0.5), Vector3(3.2, 0.6, 0.08), Color("8e1b14"), 2.0, true)
	label(parent, t, Vector3(0, 3.05, 0.56), pick(rng, ["রহিম চাচার চা", "মামার টং", "বন্ধু টি স্টল"]), 0.42, Color("fff8e1"))
	for i in 2:
		var p := People.make(rng.randi(), false, 80.0)
		p.transform = t * Transform3D(Basis(Vector3.UP, rng.randf_range(-1.0, 1.0)), Vector3(-0.7 + i * 1.4, 0.0, -1.3 if i == 0 else 1.0))
		parent.add_child(p)

static func mosque(mb: MB, t: Transform3D) -> void:
	mb.box("plaster", t, Vector3(0, 3.0, -5.0), Vector3(11, 6, 10), Color("f0ece0"))
	for i in 4:
		panel(mb, "plain", t, -4.4 + i * 2.5, -3.1 + i * 2.5, 0.3, 3.6, 0.02, Color("1f4d46"))
	var centre := Vector3(0, 6.0, -5.0)
	for i in 6:
		var a0 := i / 6.0 * PI / 2
		var a1 := (i + 1) / 6.0 * PI / 2
		mb.cylinder("gloss", t, centre + Vector3(0, sin(a0) * 3.6, 0), cos(a0) * 3.0, (sin(a1) - sin(a0)) * 3.6, Color("2e8b72"), 14, cos(a1) * 3.0)
	mb.cylinder("metal", t, centre + Vector3(0, 3.6, 0), 0.09, 1.4, Color("e0b84a"), 6)
	for x in [-6.2, 6.2]:
		mb.cylinder("plaster", t, Vector3(x, 0, -0.8), 0.7, 12.0, Color("f0ece0"), 10, 0.55)
		mb.cylinder("concrete", t, Vector3(x, 9.0, -0.8), 1.0, 0.25, Color.WHITE, 10)
		mb.cylinder("gloss", t, Vector3(x, 12.0, -0.8), 0.75, 1.5, Color("2e8b72"), 10, 0.02)

static func crane(mb: MB, t: Transform3D) -> void:
	var col := Color("c8452a")
	for x in [-6.0, 6.0]:
		for z in [-4.0, 4.0]:
			mb.beam("gloss", t * Vector3(x, 0, z), t * Vector3(x * 0.8, 26, z * 0.7), 1.0, col)
	mb.box("gloss", t, Vector3(0, 27, 0), Vector3(14, 2.2, 7), col, 2.0, true)
	mb.beam("gloss", t * Vector3(0, 28, -3), t * Vector3(0, 28, 26), 1.2, col)
	mb.beam("metal", t * Vector3(0, 38, 0), t * Vector3(0, 28.5, 24), 0.3, Color("333333"))
	mb.beam("gloss", t * Vector3(0, 28, 0), t * Vector3(0, 38, 0), 0.9, col)
	for i in 8:
		mb.box("gloss", t, Vector3(-14 + (i % 4) * 2.7, 1.3 + (i / 4) * 2.6, -9), Vector3(2.5, 2.5, 6.0), Color(GOODS[i]), 1.0)
