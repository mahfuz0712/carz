class_name Resolution
## Picks how many pixels the 3D view is drawn with.
##
## Phones have far more pixels than a moving road needs, so each preset has a ceiling; below it
## the size steps down while frames are being missed and back up when there is room.

const CEILING := {"low": 540.0, "medium": 720.0, "high": 900.0, "ultra": 1440.0}
const FLOOR := 540.0
const STEP := 0.07

var top := 1.0
var bottom := 1.0
var limit := 1.0
var target := 60.0
var _time := 0.0
var _frames := 0
var _good := 0

func reset(quality: String, viewport: Viewport, fps: int) -> void:
	var size := viewport.get_visible_rect().size if not viewport is Window else Vector2((viewport as Window).size)
	var lines := maxf(minf(size.x, size.y), 1.0)
	top = minf(Quality.SETS.get(quality, Quality.SETS.high).scale, minf(1.0, CEILING.get(quality, 900.0) / lines))
	bottom = minf(top, FLOOR / lines)
	limit = top
	var screen := DisplayServer.screen_get_refresh_rate()
	target = minf(fps, screen) if screen > 0.0 else float(fps)
	_time = 0.0
	_frames = 0
	_good = 0
	viewport.scaling_3d_scale = top

func update(delta: float, viewport: Viewport, driving: bool) -> void:
	if not driving:
		return
	_time += delta
	_frames += 1
	if _time < 2.0:
		return
	var rate := _frames / _time
	_time = 0.0
	_frames = 0
	var scale := viewport.scaling_3d_scale
	if rate < target * 0.87:
		_good = 0
		if scale > bottom:
			limit = maxf(bottom, scale - STEP * 0.5)  # do not climb back to the size that was too slow
			viewport.scaling_3d_scale = maxf(bottom, scale - STEP)
	elif rate > target * 0.96:
		_good += 1
		if _good >= 5 and scale < limit:
			_good = 0
			viewport.scaling_3d_scale = minf(limit, scale + STEP * 0.5)
	else:
		_good = 0
