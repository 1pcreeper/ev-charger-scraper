import requests
tasks = requests.get("http://127.0.0.1:8000/spot/ev-boy/tasks").json()
latest_task = tasks['data'][0]
print(latest_task)
