import http from 'k6/http';
import { sleep } from 'k6';
import exec from 'k6/execution';

// Yük başlamadan servis hazır olmalı: `up -d` servisleri yeniden oluşturduysa JVM'ler açılıyor olabilir.
// Gelmezse koşu durur; setupTimeout bu beklemeden uzun olmalı (k6'nın varsayılanı 60 sn).
export function awaitReady(baseUrl, timeoutSeconds) {
    for (let waited = 0; waited < timeoutSeconds; waited += 2) {
        const res = http.get(`${baseUrl}/actuator/health/readiness`, {
            responseCallback: http.expectedStatuses(200),
            tags: { name: 'readiness' },
        });
        if (res.status === 200) {
            return;
        }
        sleep(2);
    }
    exec.test.abort(`${baseUrl} not ready after ${timeoutSeconds}s`);
}
