.PHONY: verify backend frontend

verify: backend frontend

backend:
	cd backend && mvn -B test

frontend:
	cd frontend && npm ci && npm test && npm run build
