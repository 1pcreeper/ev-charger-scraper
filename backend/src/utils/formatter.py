from datetime import datetime
import types
from datetime import datetime , date


def get_response_datetime_str(dt: datetime) -> str:
    return dt.strftime('%Y-%m-%dT%H:%M:%SZ')

def get_geom_str(long,lat) -> str:
    return f"POINT({long} {lat})"

def datetime_to_ymd_string(date_input: datetime) -> str:
        if date_input is None:
            return ""

        # 情況 1：如果不小心傳入了「沒加括號的方法」 (例如 search_at.date)
        if isinstance(date_input, (types.BuiltinMethodType, types.BuiltinFunctionType, types.MethodType)):
            try:
                # 嘗試在函數內部幫它加上括號 () 執行，取得真正的 date 物件
                resolved_date = date_input()
                return resolved_date.strftime('%Y%m%d')
            except Exception:
                # 如果執行失敗（例如該方法需要帶參數），則回傳空字串或報錯
                return ""

        # 情況 2：如果是標準的 datetime 物件 (例如 search_at)
        if isinstance(date_input, datetime):
            return date_input.date().strftime('%Y%m%d')

        # 情況 3：如果是已經轉好的 pure date 物件 (例如 search_at.date())
        if isinstance(date_input, date):
            return date_input.strftime('%Y%m%d')