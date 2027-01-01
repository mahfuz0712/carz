class_name Report
## What the game was doing, kept on the device so that a sudden exit can be explained.

const STATE := "user://state.txt"
const SEEN := "user://exit_seen.txt"

static var before := ""  # the state the last run left behind
static var text := ""    # the report to show, if the last run ended badly

## Call once at start-up, before note() writes over the last run's state.
static func load_last(plugin: Object) -> void:
	before = FileAccess.get_file_as_string(STATE)
	text = ""
	if plugin == null:
		return
	var found := str(plugin.lastExit())
	if found == "":
		return
	var stamp := found.get_slice("|", 0)
	if stamp == FileAccess.get_file_as_string(SEEN):
		return
	FileAccess.open(SEEN, FileAccess.WRITE).store_string(stamp)
	text = "Carz %s\n%s\n%s" % [ProjectSettings.get_setting("application/config/version"), before, found.substr(stamp.length() + 1)]

static func note(g) -> void:
	var file := FileAccess.open(STATE, FileAccess.WRITE)
	if file != null:
		file.store_string("screen=%s driving=%s mode=%s road=%s km=%.1f car=%s ad=%s run=%ds mem=%dMB vmem=%dMB" % [
			g._screen, g.driving, g.mode, g.route_id, g.s / 1000.0, Save.get_v("car"), Ads.last_event,
			Time.get_ticks_msec() / 1000,
			Performance.get_monitor(Performance.MEMORY_STATIC) / 1048576,
			Performance.get_monitor(Performance.RENDER_VIDEO_MEM_USED) / 1048576])
