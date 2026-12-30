class_name Lang
## The two languages of the menus and messages.

static var english := false

static func t(bn: String, en: String) -> String:
	return en if english else bn

static func city(id: String) -> String:
	return Data.CITIES[id][1].capitalize() if english else Data.CITIES[id][0]

static func number(n: int) -> String:
	return str(n) if english else Data.bn_number(n)
