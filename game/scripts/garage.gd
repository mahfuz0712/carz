class_name Garage
extends Node3D
## A private showroom: the car on a turntable among lights, tool cabinets and tyres. Drag to turn it.

const PAINTS := ["", "c62828", "1565c0", "f4f4f2", "101113", "f0b400", "1b5e20", "6a1b9a", "ff6d00", "00838f", "ad1457"]

var turn := 0.6
var _idle := 0.0
var _table := Node3D.new()

func _ready() -> void:
	var mats := {}
	var make := func(col: String, rough: float, metal: float):
		var m := StandardMaterial3D.new()
		m.albedo_color = Color(col)
		m.roughness = rough
		m.metallic = metal
		m.vertex_color_use_as_albedo = true
		m.vertex_color_is_srgb = true
		return m
	mats["floor"] = make.call("ffffff", 0.14, 0.55)
	mats["wall"] = make.call("ffffff", 0.85, 0.0)
	mats["metal"] = make.call("ffffff", 0.3, 0.8)
	var glow: StandardMaterial3D = make.call("ffffff", 0.5, 0.0)
	glow.emission_enabled = true
	glow.emission = Color(1.0, 0.96, 0.9)
	glow.emission_energy_multiplier = 1.6
	mats["glow"] = glow
	var mb := MB.new()
	var i := Transform3D.IDENTITY
	# tiled floor, three walls behind and ceiling
	for a in 12:
		for b in 12:
			mb.box("floor", i, Vector3(-11 + a * 2.0, -0.1, -11 + b * 2.0), Vector3(1.98, 0.2, 1.98), Color("2b2e33") if (a + b) % 2 == 0 else Color("23262b"))
	for side in 4:
		var w := Transform3D(Basis(Vector3.UP, side * PI / 2), Vector3.ZERO)
		mb.box("wall", w, Vector3(0, 3.2, -12.1), Vector3(24.4, 6.8, 0.2), Color("343a44"), 3.0)
		for k in 9:
			mb.box("metal", w, Vector3(-10 + k * 2.5, 3.2, -11.95), Vector3(0.08, 6.4, 0.08), Color("5b636f"))
		mb.box("glow", w, Vector3(0, 5.2, -11.9), Vector3(20.0, 0.12, 0.06), Color.WHITE)
		mb.box("wall", w, Vector3(0, 0.5, -11.9), Vector3(24.0, 1.0, 0.1), Color("b8262a"))
	mb.box("wall", i, Vector3(0, 6.6, 0), Vector3(24.4, 0.2, 24.4), Color("1b1e23"), 3.0, true)
	for x in [-4.5, 0.0, 4.5]:
		mb.box("glow", i, Vector3(x, 6.45, 0), Vector3(0.5, 0.08, 8.0), Color.WHITE, 2.0, true)
	for side in [-1.0, 1.0]:
		# tool cabinets and tyre stacks
		for k in 4:
			var at := Vector3(side * 9.5, 0, -7.0 + k * 2.2)
			mb.box("metal", i, at + Vector3(0, 0.6, 0), Vector3(0.9, 1.2, 2.0), Color("b3261e"))
			for d in 4:
				mb.box("metal", i, at + Vector3(-side * 0.46, 0.25 + d * 0.27, 0), Vector3(0.04, 0.05, 1.6), Color("e0e3e6"))
		for k in 3:
			for h in 4:
				mb.cylinder("wall", i, Vector3(side * (6.0 + k * 1.3), h * 0.28, -10.6), 0.5, 0.26, Color("141414"), 16)
				mb.cylinder("metal", i, Vector3(side * (6.0 + k * 1.3), h * 0.28 + 0.01, -10.6), 0.24, 0.26, Color("9aa0a6"), 12)
	var room := MeshInstance3D.new()
	room.mesh = mb.mesh(mats)
	add_child(room)
	var table := MB.new()
	table.cylinder("metal", i, Vector3(0, 0.0, 0), 3.4, 0.16, Color("484e58"), 48)
	table.cylinder("glow", i, Vector3(0, 0.0, 0), 3.55, 0.06, Color.WHITE, 48)
	var disc := MeshInstance3D.new()
	disc.mesh = table.mesh(mats)
	_table.add_child(disc)
	add_child(_table)
	var banner := Label3D.new()
	banner.text = "CARZ GARAGE"
	banner.font = load("res://assets/font/HindSiliguri-Bold.ttf")
	banner.font_size = 160
	banner.pixel_size = 0.006
	banner.modulate = Color("ffb020")
	banner.position = Vector3(0, 3.7, -11.8)
	add_child(banner)
	for p in [Vector3(-4, 4.5, 3), Vector3(4, 4.5, 3), Vector3(0, 4.5, -5)]:
		var l := OmniLight3D.new()
		l.position = p
		l.omni_range = 14.0
		l.light_energy = 1.5
		add_child(l)

func spin(by: float) -> void:
	turn += by
	_idle = 3.0

## Turns the table with the car on it and frames it to the right of the menu card.
func update(delta: float, car: Node3D, camera: Camera3D) -> void:
	_idle -= delta
	if _idle <= 0.0:
		turn += delta * 0.25
	_table.rotation.y = turn
	car.transform = transform * Transform3D(Basis(Vector3.UP, turn), Vector3(0, 0.16, 0))
	camera.near = 0.2
	camera.fov = 46.0
	camera.h_offset = -1.45
	camera.look_at_from_position(position + Vector3(0, 2.1, 7.4), position + Vector3(0, 0.6, 0))
