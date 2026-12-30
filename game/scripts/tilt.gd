class_name Tilt
## Steering by turning the phone like a wheel.
##
## The angle of gravity across the screen is compared with the nearest quarter turn, so it works
## whichever way up the phone reports its screen (the two landscapes included).

const FULL_LOCK := 0.40  # radians of turn for full steering

var seen := false
var _neutral := 0.0
var _set := false

func reset() -> void:
	_set = false

func read(sensitivity: float, fallback: float) -> float:
	var g := Input.get_gravity()
	if g.length_squared() < 1.0:
		g = Input.get_accelerometer()
	return steer(g, sensitivity, fallback)

func steer(g: Vector3, sensitivity: float, fallback: float) -> float:
	# A phone lying flat has no "down" on the screen to measure from.
	if Vector2(g.x, g.y).length() < 2.0:
		return fallback
	seen = true
	var angle := atan2(g.x, -g.y)
	if not _set or absf(angle_difference(_neutral, angle)) > 1.75:
		_neutral = roundf(angle / (PI / 2)) * (PI / 2)
		_set = true
	var turned := angle_difference(_neutral, angle)
	if absf(turned) < 0.035:
		return 0.0
	return clampf(-turned * sensitivity / FULL_LOCK, -1.0, 1.0)
