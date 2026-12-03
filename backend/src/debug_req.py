import requests

resp = requests.post("http://127.0.0.1:8000/spot/ev-boy/ha-zones/async", json={
    "radiusMeters": 2500,
    "startTime": "2024-01-01T00:00:00",
    "endTime": "2024-01-02T00:00:00"
})

print(resp.status_code)
print(resp.text)