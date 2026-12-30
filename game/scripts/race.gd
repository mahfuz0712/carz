class_name Race
extends RefCounted
## Three rival cars, a countdown and a finish gate.

const NAMES := ["Rafi", "Nabila", "Tanvir"]
const PAINTS := ["f0b400", "2e7d32", "f4f4f2"]

var start := 60.0
var finish := 2500.0
var count := 3.99
var time := 0.0
var rivals: Array = []
var done_order: Array = []  # names, in the order they crossed
var over := false
var gate: Node3D

func setup(host: Node3D, from: float, distance: float, top: float, rng: RandomNumberGenerator) -> void:
	start = from
	finish = from + distance
	var lanes := [5.8, -0.0, 3.9]
	for i in 3:
		var car := Vehicles.sports_car(Color(PAINTS[i]), Color("151515"), "ঢাকা মেট্রো\nগ ২%d-%d%d১০" % [i + 1, i + 3, i + 5])
		var node := Node3D.new()
		node.add_child(car.node)
		host.add_child(node)
		rivals.append({"node": node, "car": car, "name": NAMES[i], "s": from + 4.0 + i * 2.0, "x": [5.8, 1.4, -2.2][i], "v": 0.0,
			"top": top * rng.randf_range(0.9, 1.0), "done": false, "phase": rng.randf() * TAU})

## Moves the rivals. They ease off when far ahead and push when far behind, so a race stays close.
func update(delta: float, player_s: float, route: Route, traffic: Array) -> void:
	if count > 0.0:
		count -= delta
	else:
		time += delta
	for r in rivals:
		if count <= 0.0:
			var gap: float = r.s - player_s
			var goal: float = r.top * clampf(1.0 - gap / 900.0, 0.86, 1.1)
			r.v = move_toward(r.v, goal, 11.0 * delta)
			var lane: float = 3.9 + sin(r.s * 0.011 + r.phase) * 2.0
			for t in traffic:
				var ahead: float = t.s - r.s
				if t.dir > 0.0 and ahead > -5.0 and ahead < 40.0 and absf(t.x - lane) < 2.3:
					lane = 2.0 if t.x > 3.9 else 5.9
			if not route.real.is_empty():
				for p in route.real.places:
					if p[2] == "toll" and absf(p[0] - r.s - 20.0) < 60.0:
						lane = 2.0
			r.x = move_toward(r.x, lane, 4.0 * delta)
			r.s += r.v * delta
			if not r.done and r.s >= finish:
				r.done = true
				done_order.append(r.name)
		r.node.transform = route.frame(r.s, r.x)
		for w: Node3D in r.car.wheels:
			w.rotate_x(minf(r.v * delta / 0.39, 0.9))

func place(player_s: float) -> int:
	if done_order.has("you"):
		return done_order.find("you") + 1
	var ahead := done_order.size()
	for r in rivals:
		if not r.done and r.s > player_s:
			ahead += 1
	return ahead + 1

func clear() -> void:
	for r in rivals:
		r.node.queue_free()
	rivals = []
	if gate != null:
		gate.queue_free()
		gate = null

## The finish arch; it is placed when the road has been laid that far.
func show_gate(host: Node3D, route: Route) -> void:
	if gate == null:
		gate = Node3D.new()
		var mb := MB.new()
		var i := Transform3D.IDENTITY
		for x in [-9.6, 9.6]:
			mb.box("paint", i, Vector3(x, 3.5, 0), Vector3(0.6, 7.0, 0.6), Color("202227"))
		for a in 40:
			for b in 3:
				mb.box("paint", i, Vector3(-9.75 + a * 0.5, 6.2 + b * 0.5, 0), Vector3(0.5, 0.5, 0.3), Color("111111") if (a + b) % 2 == 0 else Color("f5f5f5"), 2.0, true)
		var mi := MeshInstance3D.new()
		mi.mesh = mb.mesh(Vehicles._mats())
		gate.add_child(mi)
		Scenery.label(gate, Transform3D(Basis(Vector3.UP, PI), Vector3.ZERO), Vector3(0, 7.9, 0.2), "FINISH", 1.4, Color("ffd54f"), 600.0)
		host.add_child(gate)
	gate.transform = route.frame(finish)
