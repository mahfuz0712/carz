class_name MiniMap
extends Control
## The road around the car, seen from above with the car always heading up.

const SCALE := 1.1  # pixels per metre

var main: Node
var _wait := 0.0

func _init() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	clip_contents = true

func _process(delta: float) -> void:
	_wait -= delta
	if _wait <= 0.0 and is_visible_in_tree():
		_wait = 0.1
		queue_redraw()

func _at(s: float, x: float) -> Vector2:
	var d: Vector3 = main.route.at(s, x) - main.route.at(main.s, main.x)
	var h: float = main.route.heading(main.s)
	var ahead := d.x * sin(h) + d.z * cos(h)
	var left := d.x * cos(h) - d.z * sin(h)
	return Vector2(size.x * 0.5 - left * SCALE, size.y * 0.78 - ahead * SCALE)

func _draw() -> void:
	draw_rect(Rect2(Vector2.ZERO, size), Color(0.07, 0.13, 0.1, 0.72))
	if main == null or main.route == null:
		return
	var road := PackedVector2Array()
	var line := PackedVector2Array()
	var s: float = main.s - 60.0
	while s < main.s + 190.0:
		road.append(_at(s, 0.0))
		s += 10.0
	draw_polyline(road, Color(0.62, 0.65, 0.7), 16.0 * SCALE, true)
	draw_polyline(road, Color(1, 0.8, 0.2, 0.8), 1.5)
	for x in [-8.2, 8.2]:
		var edge := PackedVector2Array()
		var e: float = main.s - 60.0
		while e < main.s + 190.0:
			edge.append(_at(e, x))
			e += 10.0
		draw_polyline(edge, Color(1, 1, 1, 0.75), 1.5, true)
	for t in main.traffic:
		draw_circle(_at(t.s, t.x), 3.0 if t.len < 6.0 else 4.5, Color("ff6b5e") if t.dir < 0.0 else Color("ffffff"))
	for o in main._others.values():
		draw_circle(_at(o.get_meta("s"), 2.0), 4.5, Color("35c5ff"))
	if main.events.current != "":
		draw_circle(_at(main.events.at, 0.0), 6.0, Color("ffd23f"))
	var me := _at(main.s, main.x)
	draw_colored_polygon(PackedVector2Array([me + Vector2(0, -9), me + Vector2(7, 8), me + Vector2(0, 4), me + Vector2(-7, 8)]), Color("35e06f"))
	draw_rect(Rect2(Vector2.ZERO, size), Color(1, 1, 1, 0.55), false, 2.0)
