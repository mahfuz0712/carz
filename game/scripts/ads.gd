extends Node
## Rewarded ads. The Android plugin does the showing; this decides what a reward is for.

signal notice(text: String)
signal resolved(purpose: String, earned: bool)

var plugin: Object = null
var purpose := ""  # "coins" or "continue" while a request is under way
var _loaded := false
var _showing := false
var _earned := false
var _wait := 0.0
var last_event := "none"  # for the crash report

func _ready() -> void:
	process_mode = Node.PROCESS_MODE_ALWAYS
	if Engine.has_singleton("CarzAds"):
		attach(Engine.get_singleton("CarzAds"))

## Separate from _ready so that a stand-in can be attached where there is no Android.
func attach(p: Object) -> void:
	plugin = p
	plugin.connect("ad_event", _on_event)
	plugin.start()

func available() -> bool:
	return plugin != null

func busy() -> bool:
	return purpose != ""

## Shows a rewarded ad for `what`, loading one first if need be.
func request(what: String) -> void:
	if plugin == null:
		notice.emit(Lang.t("বিজ্ঞাপন পাওয়া যাচ্ছে না", "Advertisement unavailable."))
		return
	if busy():
		return
	purpose = what
	_earned = false
	if _loaded:
		_show()
	else:
		_wait = 12.0
		notice.emit(Lang.t("বিজ্ঞাপন লোড হচ্ছে…", "Loading advertisement..."))
		plugin.load()

## Stops waiting for an ad that has not appeared yet.
func cancel() -> void:
	if not _showing:
		purpose = ""

func _show() -> void:
	_showing = true
	_loaded = false
	plugin.show()

func _process(delta: float) -> void:
	if purpose != "" and not _showing:
		_wait -= delta
		if _wait <= 0.0:
			_fail()

func _fail() -> void:
	var what := purpose
	purpose = ""
	_showing = false
	notice.emit(Lang.t("বিজ্ঞাপন পাওয়া যাচ্ছে না", "Advertisement unavailable."))
	if what != "":
		resolved.emit(what, false)

func _on_event(name: String) -> void:
	last_event = name
	match name:
		"loaded":
			_loaded = true
			if purpose != "" and not _showing:
				_show()
		"load_failed":
			_loaded = false
			if purpose != "" and not _showing:
				_fail()
		"show_failed":
			if _showing:
				_fail()
		"reward":
			# Only this pays. The flag keeps a repeated callback from paying twice.
			if _showing and not _earned:
				_earned = true
				if purpose == "coins":
					Save.set_v("coins", Save.get_v("coins") + 5)
					Save.flush()
		"closed":
			if not _showing:
				return
			var what := purpose
			purpose = ""
			_showing = false
			if not _earned:
				notice.emit(Lang.t("পুরস্কার ছাড়াই বিজ্ঞাপন বন্ধ হলো", "Advertisement closed without reward."))
			elif what == "coins":
				notice.emit(Lang.t("পুরস্কার: +৫ কয়েন!", "Reward received: +5 Coins!"))
			resolved.emit(what, _earned)
