from pydantic_settings import BaseSettings, SettingsConfigDict

class Settings(BaseSettings):
    telegram_bot_token: str = ''
    osint_gateway_url: str = 'http://127.0.0.1:8080'
    osint_gateway_api_key: str = ''
    request_timeout_seconds: int = 30
    model_config = SettingsConfigDict(env_file='.env', env_file_encoding='utf-8', extra='ignore')
    @property
    def gateway_url(self) -> str:
        return self.osint_gateway_url.rstrip('/')

settings = Settings()
