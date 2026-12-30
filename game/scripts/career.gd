class_name Career
## Missions played in order. A "trip" must reach the end of a real route (within `limit` seconds,
## and with at most `bumps` collisions); a "race" must finish in `place` or better.

const MISSIONS := [
	{"type": "trip", "route": "campus", "reward": 5, "bn": "প্রথম ক্লাস: ব্র্যাক পর্যন্ত যাও", "en": "First class: drive to BRAC"},
	{"type": "trip", "route": "airport", "limit": 420, "reward": 8, "bn": "ফ্লাইট ধরো: ৭ মিনিটে বিমানবন্দর", "en": "Catch the flight: airport in 7 minutes"},
	{"type": "race", "route": "free", "dist": 2500, "place": 3, "reward": 8, "bn": "প্রথম রেস: প্রথম ৩ এ থাকো", "en": "First race: finish top 3"},
	{"type": "trip", "route": "purbachal", "bumps": 3, "reward": 10, "bn": "সাবধানে পূর্বাচল: ৩টার বেশি ধাক্কা নয়", "en": "Careful to Purbachal: at most 3 bumps"},
	{"type": "trip", "route": "setu", "limit": 300, "reward": 12, "bn": "সেতু পার: ৫ মিনিটে জাজিরা", "en": "Cross the bridge: Jajira in 5 minutes"},
	{"type": "race", "route": "airport", "dist": 5000, "place": 2, "reward": 15, "bn": "এক্সপ্রেসওয়ে রেস: প্রথম ২ এ থাকো", "en": "Expressway race: finish top 2"},
	{"type": "trip", "route": "campus", "limit": 420, "bumps": 2, "reward": 15, "bn": "পরীক্ষার সকাল: ৭ মিনিট, ২ ধাক্কা", "en": "Exam morning: 7 minutes, 2 bumps"},
	{"type": "race", "route": "setu", "dist": 8000, "place": 1, "reward": 25, "bn": "পদ্মার রাজা: সেতুর রেস জেতো", "en": "King of the Padma: win on the bridge"},
	{"type": "trip", "route": "bhanga", "bumps": 6, "reward": 40, "bn": "লম্বা যাত্রা: ঢাকা থেকে ভাঙ্গা", "en": "The long haul: Dhaka to Bhanga"},
	{"type": "race", "route": "purbachal", "dist": 11000, "place": 1, "reward": 60, "bn": "চ্যাম্পিয়ন ফাইনাল", "en": "Champion final"},
]
