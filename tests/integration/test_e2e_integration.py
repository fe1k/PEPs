import io
import math
import struct
import time
import uuid
import wave
import requests

BASE_URL = "http://localhost/api"
IOT_API_KEY = "PEPs_DEV_IOT_API_KEY_CHANGE_ME"


def generate_test_wav(duration_sec: float = 0.5, sample_rate: int = 16000) -> bytes:
    """Generates a valid 16-bit mono PCM WAV file in memory."""
    buf = io.BytesIO()
    num_samples = int(duration_sec * sample_rate)
    with wave.open(buf, "wb") as wav_file:
        wav_file.setnchannels(1)
        wav_file.setsampwidth(2)
        wav_file.setframerate(sample_rate)
        frames = bytearray()
        for i in range(num_samples):
            sample = int(16000 * math.sin(2.0 * math.pi * 440.0 * i / sample_rate))
            frames.extend(struct.pack("<h", sample))
        wav_file.writeframes(bytes(frames))
    return buf.getvalue()


def test_01_health_check_through_nginx():
    resp = requests.get(f"{BASE_URL}/health", timeout=5)
    assert resp.status_code == 200


def test_02_auth_login_me_and_logout():
    session = requests.Session()

    # Login with seeded user 'aras'
    login_resp = session.post(
        f"{BASE_URL}/auth/login",
        json={"login": "aras", "password": "admin"},
        timeout=5,
    )
    assert login_resp.status_code == 200
    assert "jwt" in session.cookies
    body = login_resp.json()
    assert body["authenticated"] is True
    assert body["login"] == "aras"

    # Verify active session
    me_resp = session.get(f"{BASE_URL}/auth/me", timeout=5)
    assert me_resp.status_code == 200
    assert me_resp.json()["login"] == "aras"

    # Logout invalidates cookie
    logout_resp = session.post(f"{BASE_URL}/auth/logout", timeout=5)
    assert logout_resp.status_code == 200

    after_logout = session.get(f"{BASE_URL}/auth/me", timeout=5)
    assert after_logout.status_code == 401


def test_03_rbac_species_isolation_and_csv_export():
    session = requests.Session()
    resp = session.post(
        f"{BASE_URL}/auth/login",
        json={"login": "aras", "password": "admin"},
        timeout=5,
    )
    assert resp.status_code == 200

    date_window = {
        "start": "2026-01-01T00:00:00",
        "end": "2026-12-31T23:59:59",
    }

    # 'aras' supervises speciesId=1 (Aras)-> Allowed
    allowed_csv = session.get(
        f"{BASE_URL}/exports/csv",
        params={"speciesId": 1, **date_window},
        timeout=5,
    )
    assert allowed_csv.status_code == 200
    assert "text/csv" in allowed_csv.headers.get("Content-Type", "")

    # 'aras' does NOT supervise speciesId=3 (Dolphins) -> Forbidden
    forbidden_csv = session.get(
        f"{BASE_URL}/exports/csv",
        params={"speciesId": 3, **date_window},
        timeout=5,
    )
    assert forbidden_csv.status_code == 403


def test_04_iot_m2m_security_and_interaction_persistence():
    payload = {
        "moduleId": 4,
        "soundId": 6,
        "interactionType": "E2E_INTEGRATION_TEST",
    }

    # Missing X-API-KEY must be rejected
    unauth = requests.post(f"{BASE_URL}/interactions", json=payload, timeout=5)
    assert unauth.status_code == 401

    # Valid X-API-KEY records heartbeat and interaction in PostgreSQL
    headers = {"X-API-KEY": IOT_API_KEY}
    hb = requests.post(f"{BASE_URL}/modules/4/heartbeat", headers=headers, timeout=5)
    assert hb.status_code in (200, 204)

    created = requests.post(
        f"{BASE_URL}/interactions",
        json=payload,
        headers=headers,
        timeout=5,
    )
    assert created.status_code == 201
    created_json = created.json()
    assert created_json["interactionType"] == "E2E_INTEGRATION_TEST"


def test_05_async_audio_pipeline_redis_to_minio():
    session = requests.Session()
    login = session.post(
        f"{BASE_URL}/auth/login",
        json={"login": "admin", "password": "admin"},
        timeout=5,
    )
    assert login.status_code == 200

    wav_bytes = generate_test_wav()
    unique_name = f"E2E_Tone_{uuid.uuid4().hex[:6]}"
    files = {"file": (f"{unique_name}.wav", wav_bytes, "audio/wav")}
    data = {"name": unique_namec, "soundType": "AMBIENT"}

    # Upload triggers 202 Accepted and publishes job to Redis stream
    upload = session.post(f"{BASE_URL}/sounds", files=files, data=data, timeout=10)
    assert upload.status_code == 202
    sound_id = upload.json()["soundId"]

    # Poll until backend-audio worker stores file in MinIO (max 10s)
    file_bytes = None
    for _ in range(10):
        time.sleep(1)
        dl = session.get(f"{BASE_URL}/sounds/{sound_id}/file", timeout=5)
        if dl.status_code == 200 and len(dl.content) > 0:
            file_bytes = dl.content
            break

    assert file_bytes is not None, "Audio worker did not persist file to MinIO in time"


def test_06_admin_audit_logs():
    session = requests.Session()
    login = session.post(
        f"{BASE_URL}/auth/login",
        json={"login": "admin", "password": "admin"},
        timeout=5,
    )
    assert login.status_code == 200

    logs = session.get(f"{BASE_URL}/audit-logs", timeout=5)
    assert logs.status_code == 200
    assert isinstance(logs.json(), list)
    assert len(logs.json()) > 0