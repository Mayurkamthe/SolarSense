document.addEventListener("DOMContentLoaded", function () {
    const REFRESH_INTERVAL_MS = 10000;
    let powerChart = null;

    function formatNumber(value, decimals) {
        if (value === null || value === undefined || Number.isNaN(Number(value))) {
            return "--";
        }
        return Number(value).toFixed(decimals);
    }

    function formatTimestamp(ts) {
        if (!ts) {
            return "-";
        }
        return String(ts).replace("T", " ").substring(0, 19);
    }

    function escapeHtml(str) {
        if (str === null || str === undefined) {
            return "";
        }
        return String(str)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function initOrUpdateChart(chartData) {
        const canvas = document.getElementById("powerChart");
        const emptyMsg = document.getElementById("chart-empty-msg");
        if (!canvas || typeof Chart === "undefined") {
            return;
        }

        const labels = chartData.labels || [];
        const expected = chartData.expectedPower || [];
        const actual = chartData.actualPower || [];

        if (labels.length === 0) {
            if (emptyMsg) {
                emptyMsg.classList.remove("hidden");
            }
            if (powerChart) {
                powerChart.data.labels = [];
                powerChart.data.datasets[0].data = [];
                powerChart.data.datasets[1].data = [];
                powerChart.update("none");
            }
            return;
        }

        if (emptyMsg) {
            emptyMsg.classList.add("hidden");
        }

        if (!powerChart) {
            powerChart = new Chart(canvas.getContext("2d"), {
                type: "line",
                data: {
                    labels: labels,
                    datasets: [
                        {
                            label: "Expected Power (W)",
                            data: expected,
                            borderColor: "#616e7c",
                            backgroundColor: "#616e7c",
                            borderWidth: 2,
                            borderDash: [5, 4],
                            pointRadius: 2,
                            tension: 0.15,
                            fill: false
                        },
                        {
                            label: "Actual Power (W)",
                            data: actual,
                            borderColor: "#2e6f40",
                            backgroundColor: "#2e6f40",
                            borderWidth: 2,
                            pointRadius: 2.5,
                            tension: 0.15,
                            fill: false
                        }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    animation: false,
                    interaction: {
                        mode: "index",
                        intersect: false
                    },
                    plugins: {
                        legend: {
                            position: "top",
                            align: "end",
                            labels: {
                                boxWidth: 14,
                                usePointStyle: false,
                                color: "#1f2933"
                            }
                        }
                    },
                    scales: {
                        x: {
                            ticks: {
                                color: "#52606d",
                                maxTicksLimit: window.innerWidth < 640 ? 5 : 8
                            },
                            grid: {
                                color: "#e4e7eb"
                            }
                        },
                        y: {
                            beginAtZero: true,
                            suggestedMax: 110,
                            title: {
                                display: true,
                                text: "Power (W)",
                                color: "#52606d"
                            },
                            ticks: {
                                color: "#52606d"
                            },
                            grid: {
                                color: "#e4e7eb"
                            }
                        }
                    }
                }
            });
        } else {
            powerChart.data.labels = labels;
            powerChart.data.datasets[0].data = expected;
            powerChart.data.datasets[1].data = actual;
            powerChart.update("none");
        }
    }

    function updateNavbar(data) {
        const dot = document.getElementById("nav-status-dot");
        const statusText = document.getElementById("nav-status-text");
        const lastUpdated = document.getElementById("nav-last-updated");

        if (dot && statusText) {
            if (data.deviceOnline) {
                dot.classList.add("online");
                dot.classList.remove("offline");
                statusText.textContent = "Online";
            } else {
                dot.classList.remove("online");
                dot.classList.add("offline");
                statusText.textContent = "Offline";
            }
        }
        if (lastUpdated) {
            lastUpdated.textContent = data.lastUpdated ? data.lastUpdated : "No readings yet";
        }
    }

    function updateDustBar(dustValue, hasData) {
        const fill = document.getElementById("dust-bar-fill");
        if (!fill) {
            return;
        }
        fill.classList.remove("elevated", "high");
        if (!hasData || dustValue === null || dustValue === undefined) {
            fill.style.width = "0%";
            return;
        }
        const dust = Number(dustValue);
        const pct = Math.max(0, Math.min(100, dust * 2.5));
        fill.style.width = pct.toFixed(0) + "%";
        if (dust >= 20) {
            fill.classList.add("high");
        } else if (dust >= 10) {
            fill.classList.add("elevated");
        }
    }

    function updateDashboardDom(data) {
        updateNavbar(data);

        const emptyBanner = document.getElementById("empty-state-banner");
        const hasData = Boolean(data.hasData && data.latest);
        if (emptyBanner) {
            emptyBanner.classList.toggle("hidden", hasData);
        }

        const latest = data.latest;
        const setText = (id, text) => {
            const el = document.getElementById(id);
            if (el) {
                el.textContent = text;
            }
        };

        if (hasData) {
            setText("metric-actual-power", formatNumber(latest.actualPower, 2) + " W");
            setText("metric-expected-power", formatNumber(latest.expectedPower, 2) + " W");
            setText("metric-loss-pct", formatNumber(latest.lossPercentage, 1) + " %");
            setText("metric-power-loss-w", formatNumber(latest.powerLoss, 2) + " W loss");
            setText("metric-today-energy", formatNumber(data.todayEnergyLoss, 4) + " kWh");
            setText("metric-today-financial", "Est. financial loss: ₹" + formatNumber(data.todayFinancialLoss, 2));

            setText("sensor-device-id", latest.deviceId || "ESP32_SOLAR_001");
            setText("val-voltage", formatNumber(latest.voltage, 2) + " V");
            setText("val-current", formatNumber(latest.current, 2) + " A");
            setText("val-temperature", formatNumber(latest.temperature, 1) + " °C");
            setText("val-irradiance", formatNumber(latest.irradiance, 0) + " W/m²");
            setText("val-dust", formatNumber(latest.dustPercentage, 1) + " %");
            setText("val-rain", latest.rainDetected ? "Yes (Rain)" : "No (Dry)");
            updateDustBar(latest.dustPercentage, true);
        } else {
            setText("metric-actual-power", "--");
            setText("metric-expected-power", "--");
            setText("metric-loss-pct", "--");
            setText("metric-power-loss-w", "Awaiting readings");
            setText("metric-today-energy", "--");
            setText("metric-today-financial", "No accumulated loss today");

            setText("val-voltage", "--");
            setText("val-current", "--");
            setText("val-temperature", "--");
            setText("val-irradiance", "--");
            setText("val-dust", "--");
            setText("val-rain", "--");
            updateDustBar(0, false);
        }

        if (data.decision) {
            setText("dec-condition", data.decision.condition);
            setText("dec-recommendation", data.decision.recommendation);
            setText("dec-energy", formatNumber(data.decision.recoverableEnergyKwh, 3) + " kWh");
            setText("dec-benefit", "₹" + formatNumber(data.decision.estimatedFinancialBenefit, 2));
            setText("dec-cost", "₹" + formatNumber(data.decision.cleaningCost, 2));
            setText("dec-reason", data.decision.reason);

            const autoCleanEl = document.getElementById("dec-autoclean");
            if (autoCleanEl) {
                const modeLabel = data.autoCleanEnabled ? "Auto Enabled" : "Manual Only";
                const cmdState = data.commandStatus && data.commandStatus.state ? data.commandStatus.state : "Standby";
                autoCleanEl.textContent = modeLabel + " · " + cmdState;
                autoCleanEl.classList.toggle("highlight-action", Boolean(data.commandStatus && data.commandStatus.pending));
            }

            const recEl = document.getElementById("dec-recommendation");
            if (recEl) {
                recEl.classList.remove("highlight-action", "highlight-warn");
                if (data.decision.cleaningAppropriate) {
                    recEl.classList.add("highlight-action");
                } else if (data.decision.recommendation === "Inspection required") {
                    recEl.classList.add("highlight-warn");
                }
            }

            const reasonEl = document.getElementById("dec-reason");
            if (reasonEl) {
                reasonEl.classList.remove("reason-warn", "reason-muted");
                if (data.decision.recommendation === "Inspection required") {
                    reasonEl.classList.add("reason-warn");
                } else if (
                    !hasData ||
                    data.decision.recommendation === "Insufficient sunlight" ||
                    data.decision.recommendation === "Postpone cleaning"
                ) {
                    reasonEl.classList.add("reason-muted");
                }
            }

            const btnClean = document.getElementById("btn-mark-cleaned");
            if (btnClean) {
                btnClean.classList.toggle("hidden", !data.decision.cleaningAppropriate);
            }
        }

        const tbody = document.getElementById("recent-readings-body");
        if (tbody) {
            const rows = data.recentReadings || [];
            if (rows.length === 0) {
                tbody.innerHTML = '<tr class="empty-row"><td colspan="10" class="text-muted">No sensor readings recorded yet.</td></tr>';
            } else {
                tbody.innerHTML = rows.map(r => `
                    <tr>
                        <td data-label="Timestamp">${escapeHtml(formatTimestamp(r.timestamp))}</td>
                        <td data-label="Voltage (V)">${formatNumber(r.voltage, 2)}</td>
                        <td data-label="Current (A)">${formatNumber(r.current, 2)}</td>
                        <td data-label="Temp (°C)">${formatNumber(r.temperature, 1)}</td>
                        <td data-label="Irradiance (W/m²)">${formatNumber(r.irradiance, 0)}</td>
                        <td data-label="Dust (%)">${formatNumber(r.dustPercentage, 1)}</td>
                        <td data-label="Actual (W)">${formatNumber(r.actualPower, 2)}</td>
                        <td data-label="Expected (W)">${formatNumber(r.expectedPower, 2)}</td>
                        <td data-label="Loss (%)">${formatNumber(r.lossPercentage, 1)}</td>
                        <td data-label="Status">${escapeHtml(r.recommendation)}</td>
                    </tr>
                `).join("");
            }
        }
    }

    async function refreshDashboard() {
        const refreshBtn = document.getElementById("btn-refresh-now");
        if (refreshBtn) {
            refreshBtn.disabled = true;
        }
        try {
            const [dashResp, chartResp] = await Promise.all([
                fetch("/api/dashboard", { cache: "no-store" }),
                fetch("/api/chart-data", { cache: "no-store" })
            ]);
            if (dashResp.ok) {
                const dashData = await dashResp.json();
                updateDashboardDom(dashData);
            }
            if (chartResp.ok) {
                const chartData = await chartResp.json();
                initOrUpdateChart(chartData);
            }
        } catch (err) {
            console.warn("Dashboard refresh failed:", err);
        } finally {
            if (refreshBtn) {
                refreshBtn.disabled = false;
            }
        }
    }

    const refreshBtn = document.getElementById("btn-refresh-now");
    if (refreshBtn) {
        refreshBtn.addEventListener("click", refreshDashboard);
    }

    const markCleanedBtn = document.getElementById("btn-mark-cleaned");
    if (markCleanedBtn) {
        markCleanedBtn.addEventListener("click", async function () {
            markCleanedBtn.disabled = true;
            try {
                const resp = await fetch("/cleaning/complete", {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        "Accept": "application/json"
                    },
                    body: JSON.stringify({
                        notes: "Marked as cleaned from Overview dashboard"
                    })
                });
                if (resp.ok) {
                    const feedback = document.getElementById("action-feedback");
                    if (feedback) {
                        feedback.textContent = "Cleaning recorded. Simulated dust reset command queued for ESP32.";
                        feedback.classList.remove("hidden");
                    }
                    await refreshDashboard();
                }
            } catch (err) {
                console.warn("Failed to record cleaning:", err);
            } finally {
                markCleanedBtn.disabled = false;
            }
        });
    }

    refreshDashboard();
    setInterval(refreshDashboard, REFRESH_INTERVAL_MS);
});
