// Hardcoded HA (Housing Authority) Zones
// Requires latitude and longitude to be populated properly. I'll use placeholders that the user can update later, 
// or I can geocode them roughly for Hong Kong if needed. For now, we'll assign approx HK coordinates.

export interface HAZone {
  id: string;
  name: string;
  lat: number;
  long: number;
}

// Approximate coordinates for these estates in Hong Kong. 
// These can be adjusted for exact precision later.
export const HA_ZONES: HAZone[] = [
  { id: "001", name: "HA_屯門_兆康苑停車場", lat: 22.4116, long: 113.9783 },
  { id: "002", name: "HA_屯門_欣田邨停車場", lat: 22.4214, long: 113.9780 },
  { id: "003", name: "HA_沙田_美田邨停車場", lat: 22.3750, long: 114.1750 },
  { id: "004", name: "HA_觀塘_大本型停車場", lat: 22.2965, long: 114.2384 },
  { id: "005", name: "HA_軍地_山麗苑停車場", lat: 22.5110, long: 114.1680 },
  { id: "006", name: "HA_馬鞍山_錦駿苑停車場", lat: 22.4167, long: 114.2250 },
  { id: "007", name: "HA_啟德_啟晴邨停車場", lat: 22.3308, long: 114.2016 },
  { id: "008", name: "HA_啟德_德朗邨停車場", lat: 22.3305, long: 114.2040 },
  { id: "009", name: "HA_調景嶺_善明邨停車場", lat: 22.3050, long: 114.2540 },
  { id: "010", name: "HA_彩虹_彩德邨停車場", lat: 22.3300, long: 114.2140 },
  { id: "011", name: "HA_九龍灣_順緻苑停車場", lat: 22.3315, long: 114.2230 },
  { id: "012", name: "HA_藍田_康華苑停車場", lat: 22.3110, long: 114.2370 },
  { id: "013", name: "HA_青衣_長青邨停車場", lat: 22.3450, long: 114.1080 },
  { id: "014", name: "HA_青衣_長青邨停車場_青松樓", lat: 22.3455, long: 114.1075 },
  { id: "015", name: "HA_青衣_長青邨停車場_青荷樓", lat: 22.3445, long: 114.1085 },
  { id: "016", name: "HA_大圍_美城苑停車場", lat: 22.3760, long: 114.1755 },
  { id: "017", name: "HA_上水_祥龍圍邨停車場", lat: 22.4970, long: 114.1250 },
  { id: "018", name: "HA_元朗_水邊圍邨停車場", lat: 22.4450, long: 114.0200 },
  { id: "019", name: "HA_屯門_兆山苑停車場", lat: 22.3800, long: 113.9650 },
  { id: "020", name: "HA_長沙灣_海達邨停車場", lat: 22.3320, long: 114.1520 },
  { id: "021", name: "HA_美孚_清麗苑停車場", lat: 22.3360, long: 114.1370 },
  { id: "022", name: "HA_長沙灣_高盛臺停車場", lat: 22.3380, long: 114.1580 },
  { id: "023", name: "HA_茘景_翠瑤苑停車場", lat: 22.3450, long: 114.1280 },
  { id: "024", name: "HA_茘景_悅麗苑停車場", lat: 22.3460, long: 114.1300 },
  { id: "025", name: "HA_葵涌_象山邨停車場", lat: 22.3780, long: 114.1400 },
  { id: "026", name: "HA_荃灣_福來邨停車場", lat: 22.3720, long: 114.1110 },
  { id: "027", name: "HA_火炭_彩禾苑停車場", lat: 22.3950, long: 114.1950 }
];

// Helper to calculate distance in meters between two lat/long points (Haversine)
export const getDistance = (lat1: number, lon1: number, lat2: number, lon2: number) => {
  const R = 6371e3; // metres
  const φ1 = lat1 * Math.PI/180;
  const φ2 = lat2 * Math.PI/180;
  const Δφ = (lat2-lat1) * Math.PI/180;
  const Δλ = (lon2-lon1) * Math.PI/180;

  const a = Math.sin(Δφ/2) * Math.sin(Δφ/2) +
          Math.cos(φ1) * Math.cos(φ2) *
          Math.sin(Δλ/2) * Math.sin(Δλ/2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1-a));

  return R * c; // in metres
};
