class_name Route
## An endless road: a centre line, plus the legs from city to city laid along it.

const STEP := 4.0
const CITY := 700.0

var points := PackedVector2Array([Vector2.ZERO])
var headings := PackedFloat32Array([0.0])
var legs: Array = []  # {from, to, start, end, seed}
var origin := Vector2.ZERO
var _noise := FastNoiseLite.new()

func _init(city: String, to: String) -> void:
	_noise.seed = 11
	_noise.frequency = 1.0 / 700.0
	_noise.fractal_octaves = 2
	add_leg(city, to)

func add_leg(from: String, to: String) -> void:
	var start: float = 0.0 if legs.is_empty() else legs.back().end
	var length := clampf(Data.road_km(from, to) * 30.0, 2600.0, 5200.0) + CITY * 2.0
	legs.append({"from": from, "to": to, "start": start, "end": start + length, "seed": hash(from + to) & 0xffff})
	if legs.size() > 4:
		legs.pop_front()

## Sends the newest leg to another city, keeping where it starts.
func replace_leg(to: String) -> void:
	var old: Dictionary = legs.pop_back()
	var length := clampf(Data.road_km(old.from, to) * 30.0, 2600.0, 5200.0) + CITY * 2.0
	legs.append({"from": old.from, "to": to, "start": old.start, "end": old.start + length, "seed": old.seed})

func _extend(s: float) -> void:
	while (points.size() - 2) * STEP < s:
		var i := points.size() - 1
		var at := i * STEP
		var bend := _noise.get_noise_1d(at)
		bend = signf(bend) * maxf(absf(bend) - 0.12, 0.0) * 0.0065
		var h := headings[i] + bend * STEP
		headings.append(h)
		points.append(points[i] + Vector2(sin(h), cos(h)) * STEP)

func heading(s: float) -> float:
	s = maxf(s, 0.0)
	_extend(s)
	var i := int(s / STEP)
	return lerpf(headings[i], headings[i + 1], s / STEP - i)

## World position of the point `x` metres left of the centre line at distance `s`.
func at(s: float, x := 0.0, y := 0.0) -> Vector3:
	var h := heading(s)
	var c := maxf(s, 0.0)
	var i := int(c / STEP)
	var p := points[i].lerp(points[i + 1], c / STEP - i) - origin
	if s < 0.0:
		p += Vector2(sin(h), cos(h)) * s
	return Vector3(p.x + cos(h) * x, y, p.y - sin(h) * x)

## A frame at distance s whose +X is left, +Z is forward.
func frame(s: float, x := 0.0, y := 0.0) -> Transform3D:
	return Transform3D(Basis(Vector3.UP, heading(s)), at(s, x, y))

func leg_at(s: float) -> Dictionary:
	for leg in legs:
		if s < leg.end:
			return leg
	return legs.back()

## The city whose streets are at s, or "" on the open highway.
func city_at(s: float) -> String:
	var leg := leg_at(s)
	if s - leg.start < CITY:
		return leg.from
	if leg.end - s < CITY:
		return leg.to
	if s >= leg.end:
		return leg.to
	return ""
