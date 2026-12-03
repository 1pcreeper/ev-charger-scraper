import asyncio
import aiohttp

async def run():
    async with aiohttp.ClientSession() as session:
        payload = {
            "radiusMeters": 2500,
            "startTime": "2024-01-01T00:00:00",
            "endTime": "2024-01-02T00:00:00"
        }
        async with session.post('http://127.0.0.1:8000/spot/ev-boy/ha-zones/async', json=payload) as resp:
            data = await resp.json()
            print("POST:", data)
            if not data.get('success'): return
            task_id = data['data']['taskId']
            
            for _ in range(5):
                await asyncio.sleep(2)
                async with session.get(f'http://127.0.0.1:8000/spot/ev-boy/task/{task_id}') as task_resp:
                    task_data = await task_resp.json()
                    print("GET:", task_data)

asyncio.run(run())
