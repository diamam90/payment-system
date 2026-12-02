DOCKER_COMPOSE = docker-compose
NEXUS_URL = http://localhost:8800
NEXUS_USERNAME = admin
NEXUS_PASSWORD = admin

INFRA_SERVICES ?= nexus keycloak keycloak-postgres person-db \
    prometheus loki tempo grafana \
    kafka kafka-ui transaction-db1 transaction-db2 transaction-db3 currency-rate-db \
    fake-payment-provider fake-payment-provider-db payment-service-db

.PHONY: all up start stop logs rebuild infra infra-logs infra-stop eula-agree

all: up build-artifact start

ifeq ($(OS),Windows_NT)
WAIT_CMD = powershell -Command "while ($$true) { \
		try { \
			Invoke-WebRequest -UseBasicParsing -Uri $(NEXUS_URL)/service/rest/v1/status -ErrorAction Stop; \
			break \
		} \
		catch { \
			Write-Host 'Nexus not ready, sleeping...'; \
			Start-Sleep -Seconds 5 \
		} \
	}"
else
WAIT_CMD = until curl -I $(NEXUS_URL)/service/rest/v1/status; do \
echo 'Nexus not ready, sleeping...'; sleep 5; \
done
endif

DISCLAIMER_VALUE = $$(curl -s -X GET -u $(NEXUS_USERNAME):$(NEXUS_PASSWORD) $(NEXUS_URL)/service/rest/v1/system/eula | jq -r '.disclaimer')
JSON_STRING = $$(jq -n --arg arg1 "$(DISCLAIMER_VALUE)"  '{ accepted: true, disclaimer: $$arg1 }')

eula-agree:
	$$(curl -s -X POST -d "$(JSON_STRING)" -H "Content-Type: application/json" -H "Accept: application/json" -u $(NEXUS_USERNAME):$(NEXUS_PASSWORD) $(NEXUS_URL)/service/rest/v1/system/eula)

up: 
	$(DOCKER_COMPOSE) up -d nexus
	@echo "Waiting Nexus . . ."
	@$(WAIT_CMD)
	@echo "Nexus ready"

build-artifact: up eula-agree
	$(DOCKER_COMPOSE) build person-service --no-cache
	$(DOCKER_COMPOSE) build transaction-service --no-cache
	$(DOCKER_COMPOSE) build currency-rate-service-1 --no-cache
	$(DOCKER_COMPOSE) build currency-rate-service-2 --no-cache
	$(DOCKER_COMPOSE) build currency-rate-service-3 --no-cache
	$(DOCKER_COMPOSE) build fake-payment-provider --no-cache
	$(DOCKER_COMPOSE) build payment-service --no-cache
	$(DOCKER_COMPOSE) build individuals-api --no-cache

start: 
	$(DOCKER_COMPOSE) up -d

down:
	$(DOCKER_COMPOSE) down -v

clean: down
	rm -rf ./individuals-api/build
	rm -rf ./person-service/build
	rm -rf ./transaction-service/build
	rm -rf ./currency-rate-service/build
	rm -rf ./payment-provider-service/build
	rm -rf ./payment-service/build

logs: 
	$(DOCKER_COMPOSE) logs -f --tail=200

infra-up:
	@echo "Start infrastructure services: $(INFRA_SERVICES)"
	$(DOCKER_COMPOSE) up -d $(INFRA_SERVICES)
	@echo "Waiting Nexus . . ."
	@$(WAIT_CMD)

infra-logs:
	$(DOCKER_COMPOSE) logs -f --tail=200 $(INFRA_SERVICES)

infra-down:
	$(DOCKER_COMPOSE) down -v $(INFRA_SERVICES)

rebuild: clean all
