
import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
    stages: [
        { duration: '20s', target: 1 },
        { duration: '20s', target: 5 },
        { duration: '20s', target: 10 },
        { duration: '10s', target: 0 },
    ],

    thresholds: {
        http_req_failed: ['rate<0.05'],
    },
    summaryTrendStats: [
        'avg',
        'min',
        'med',
        'max',
        'p(90)',
        'p(95)',
        'p(99)',
    ]
};

const BASE_URL = 'http://host.docker.internal:8080';

export default function () {

    const response = http.get(
        `${BASE_URL}/api/v1/products?page=0&size=20&sortBy=id&direction=asc`
    );

    check(response, {
        'status is 200': (r) => r.status === 200,
        'response has content': (r) => {
            try {
                return JSON.parse(r.body).content.length > 0;
            } catch (e) {
                return false;
            }
        },
    });

    sleep(1);
}
