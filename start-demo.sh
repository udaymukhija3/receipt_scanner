#!/bin/bash
# Quick start script for Receipt Scanner demo
#
# This script starts all services needed for the demo:
# - PostgreSQL (Docker)
# - MinIO (Docker)
# - Spring Boot backend
# - React frontend
#
# Usage: ./start-demo.sh

set -e

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}╔════════════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║          Receipt Scanner - Demo Quick Start               ║${NC}"
echo -e "${BLUE}╔════════════════════════════════════════════════════════════╗${NC}"
echo ""

# Check prerequisites
echo -e "${YELLOW}[1/5] Checking prerequisites...${NC}"

if ! command -v docker &> /dev/null; then
    echo -e "${RED}❌ Docker not found. Please install Docker first.${NC}"
    exit 1
fi

if ! command -v docker-compose &> /dev/null; then
    echo -e "${RED}❌ Docker Compose not found. Please install Docker Compose first.${NC}"
    exit 1
fi

if ! command -v mvn &> /dev/null; then
    echo -e "${RED}❌ Maven not found. Please install Maven first.${NC}"
    exit 1
fi

if ! command -v node &> /dev/null; then
    echo -e "${RED}❌ Node.js not found. Please install Node.js 18+ first.${NC}"
    exit 1
fi

echo -e "${GREEN}✅ All prerequisites installed${NC}"
echo ""

# Start Docker services
echo -e "${YELLOW}[2/5] Starting Docker services (PostgreSQL + MinIO)...${NC}"
docker-compose up -d

# Wait for PostgreSQL to be ready
echo -e "${BLUE}Waiting for PostgreSQL to be ready...${NC}"
sleep 5

# Check if PostgreSQL is ready
until docker exec receipt_scanner-postgres-1 pg_isready -U postgres > /dev/null 2>&1; do
    echo -e "${BLUE}Waiting for PostgreSQL...${NC}"
    sleep 2
done

echo -e "${GREEN}✅ PostgreSQL ready${NC}"
echo -e "${GREEN}✅ MinIO ready${NC}"
echo ""

# Build backend
echo -e "${YELLOW}[3/5] Building Spring Boot backend...${NC}"
mvn clean install -DskipTests

echo -e "${GREEN}✅ Backend built${NC}"
echo ""

# Start backend in background
echo -e "${YELLOW}[4/5] Starting Spring Boot backend...${NC}"
mvn spring-boot:run > backend.log 2>&1 &
BACKEND_PID=$!
echo $BACKEND_PID > .backend.pid

echo -e "${BLUE}Waiting for backend to start...${NC}"
sleep 10

# Wait for backend to be ready
until curl -s http://localhost:8080/actuator/health > /dev/null 2>&1; do
    echo -e "${BLUE}Waiting for backend (http://localhost:8080)...${NC}"
    sleep 3
done

echo -e "${GREEN}✅ Backend running on http://localhost:8080${NC}"
echo ""

# Start frontend
echo -e "${YELLOW}[5/5] Starting React frontend...${NC}"
cd frontend

# Install dependencies if needed
if [ ! -d "node_modules" ]; then
    echo -e "${BLUE}Installing frontend dependencies...${NC}"
    npm install
fi

# Start frontend in background
npm run dev > ../frontend.log 2>&1 &
FRONTEND_PID=$!
echo $FRONTEND_PID > ../.frontend.pid

cd ..

echo -e "${BLUE}Waiting for frontend to start...${NC}"
sleep 5

echo -e "${GREEN}✅ Frontend running on http://localhost:5173${NC}"
echo ""

# Summary
echo -e "${BLUE}╔════════════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║                   🎉 Demo Ready!                           ║${NC}"
echo -e "${BLUE}╔════════════════════════════════════════════════════════════╗${NC}"
echo ""
echo -e "${GREEN}✅ All services started successfully!${NC}"
echo ""
echo -e "${YELLOW}Services:${NC}"
echo -e "  Frontend:    ${GREEN}http://localhost:5173${NC}"
echo -e "  Backend API: ${GREEN}http://localhost:8080${NC}"
echo -e "  MinIO:       ${GREEN}http://localhost:9001${NC} (admin/minioadmin)"
echo -e "  PostgreSQL:  ${GREEN}localhost:5432${NC} (postgres/password)"
echo ""
echo -e "${YELLOW}Logs:${NC}"
echo -e "  Backend:  tail -f backend.log"
echo -e "  Frontend: tail -f frontend.log"
echo -e "  Docker:   docker-compose logs -f"
echo ""
echo -e "${YELLOW}To stop:${NC}"
echo -e "  ./stop-demo.sh"
echo ""
echo -e "${BLUE}Opening frontend in browser...${NC}"
sleep 2

# Open browser (works on macOS, Linux, WSL)
if command -v open &> /dev/null; then
    open http://localhost:5173
elif command -v xdg-open &> /dev/null; then
    xdg-open http://localhost:5173
elif command -v wslview &> /dev/null; then
    wslview http://localhost:5173
else
    echo -e "${YELLOW}Please open http://localhost:5173 in your browser${NC}"
fi

echo ""
echo -e "${GREEN}Happy demoing! 🚀${NC}"
echo ""
