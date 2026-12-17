
function getUploadedImageUrl(imagePath) {
    if (!imagePath) {
        return "";
    }

    const normalizedPath = String(imagePath).replace(/\\/g, "/");
    const fileName = normalizedPath.split("/").pop();

    if (!fileName) {
        return "";
    }

    return "http://localhost:8080/api/reports/image/" +
        encodeURIComponent(fileName);
}



function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, char => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    })[char]);
}

async function loadReports() {

    const reportsDiv = document.getElementById("reports");
    const reportSelect = document.getElementById("reportId");

    if (!reportsDiv || !reportSelect) return;

    reportsDiv.innerText = "Loading reports...";

    try {
        const response = await fetch("http://localhost:8080/api/reports");

        if (!response.ok) {
            throw new Error("Failed to load reports");
        }

        const reports = await response.json();

        const activeReports = reports.filter(
            report => report.status !== "COMPLETED"
        );

        reportsDiv.innerHTML = "";
        reportSelect.innerHTML =
            "<option value=''>Select Report</option>";

        if (activeReports.length === 0) {
            reportsDiv.innerText = "No active reports.";
            return;
        }

        activeReports.forEach(report => {

            const id = report.id;
            const wasteType = report.wasteType || "Unclassified";
            const status = report.status || "REPORTED";

            const categories = [
                "Plastic",
                "Paper",
                "Glass",
                "Metal",
                "Organic",
                "E-waste",
                "Other",
                "Unclassified"
            ];

            reportSelect.innerHTML +=
                `<option value="${id}">
                    Report #${id} - ${escapeHtml(wasteType)}
                </option>`;

            const options = categories.map(category =>
                `<option value="${category}"
                    ${category === wasteType ? "selected" : ""}>
                    ${category}
                </option>`
            ).join("");

            let duplicateInfo = "";

            if (status === "POSSIBLE_DUPLICATE") {
                duplicateInfo = `
                    <p><b>Duplicate Confidence:</b>
                    ${escapeHtml(report.duplicateConfidence)}%</p>

                    <p><b>Similar Report:</b>
                    #${escapeHtml(report.duplicateOfReportId)}</p>
                `;
            }

            reportsDiv.innerHTML += `
                <div class="card">

                    <h3>Report #${id}</h3>

                    <p><b>Tracking Code:</b>
                    ${escapeHtml(report.hashCode || "N/A")}</p>

                    <p><b>Current Waste Type:</b>
                    ${escapeHtml(wasteType)}</p>

                    <p><b>Location:</b>
                    ${escapeHtml(report.location || "Unknown")}</p>

                    <p><b>Status:</b>
                    ${escapeHtml(status)}</p>

                    ${duplicateInfo}

                    <p><b>Description:</b>
                    ${escapeHtml(report.description || "No description")}</p>

                    <label for="wasteType-${id}">
                        Correct Waste Category
                    </label>

                    <select id="wasteType-${id}">
                        ${options}
                    </select>

                    <button onclick="saveWasteType(${id})">
                        Save Category
                    </button>

                    <p id="categoryResult-${id}"></p>

                </div>
            `;
        });

    } catch (error) {
        reportsDiv.innerText =
            "Could not connect to EcoSphere server.";

        console.error(error);
    }
}


// Save corrected waste category
async function saveWasteType(reportId) {

    const select = document.getElementById(
        `wasteType-${reportId}`
    );

    const result = document.getElementById(
        `categoryResult-${reportId}`
    );

    if (!select || !result) return;

    const wasteType = select.value;

    result.innerText = "Saving...";

    try {

        const response = await fetch(
            `http://localhost:8080/api/reports/${reportId}/waste-type`,
            {
                method: "PUT",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    wasteType: wasteType
                })
            }
        );

        if (!response.ok) {
            const error = await response.text();
            throw new Error(error || "Category update failed");
        }

        result.innerText =
            "Category updated successfully.";

        await loadReports();

    } catch (error) {

        result.innerText =
            "Update failed: " + error.message;

        console.error(error);
    }
}



async function loadWorkers() {

                    const workersDiv =
                        document.getElementById("workers");

                    const workerSelect =
                        document.getElementById("workerId");

                    if (!workersDiv) {
                        console.error("Element with id='workers' not found.");
                        return;
                    }

                    if (!workerSelect) {
                        console.error("Element with id='workerId' not found.");
                        return;
                    }

                    workersDiv.innerText = "Loading workers...";

                    try {

                        const response = await fetch(
                            "http://localhost:8080/api/workers"
                        );

                        if (!response.ok) {
                            throw new Error("Failed to load workers");
                        }

                        const workers = await response.json();

                        workersDiv.innerHTML = "";

                        workerSelect.innerHTML =
                            "<option value=''>Select Worker</option>";

                        if (workers.length === 0) {

                            workersDiv.innerText =
                                "No workers available.";

                            return;
                        }

                        workers.forEach(worker => {

                            workerSelect.innerHTML +=

                                "<option value='" +
                                worker.id +
                                "'>" +

                                worker.name +

                                " (ID: " +
                                worker.id +
                                ")" +

                                "</option>";

                            workersDiv.innerHTML +=

                                "<div class='card'>" +

                                "<h3>" +
                                worker.name +
                                "</h3>" +

                                "<p><b>Email:</b> " +
                                worker.email +
                                "</p>" +

                                "<p><b>Phone:</b> " +
                                (worker.phone || "N/A") +
                                "</p>" +

                                "<p><b>Status:</b> " +
                                (worker.status || "UNKNOWN") +
                                "</p>" +

                                "</div>";
                        });

                    } catch (error) {

                        workersDiv.innerText =
                            "Could not connect to EcoSphere server.";

                        console.error(error);
                    }
                }


                async function assignReport() {

                    const reportIdElement =
                        document.getElementById("reportId");

                    const workerIdElement =
                        document.getElementById("workerId");

                    const result =
                        document.getElementById("assignResult");

                    if (!reportIdElement ||
                        !workerIdElement ||
                        !result) {

                        console.error(
                            "Assignment form elements are missing."
                        );

                        return;
                    }

                    const reportId =
                        reportIdElement.value;

                    const workerId =
                        workerIdElement.value;

                    if (!reportId || !workerId) {

                        result.innerText =
                            "Select a report and worker.";

                        return;
                    }

                    const body = {

                        reportId: parseInt(reportId),

                        workerId: parseInt(workerId),

                        status: "ASSIGNED"
                    };

                    try {

                        const response = await fetch(
                            "http://localhost:8080/api/assignments",
                            {
                                method: "POST",

                                headers: {
                                    "Content-Type": "application/json"
                                },

                                body: JSON.stringify(body)
                            }
                        );

                        if (!response.ok) {

                            const errorText =
                                await response.text();

                            result.innerText =
                                "Assignment failed: " +
                                errorText;

                            return;
                        }

                        const assignment =
                            await response.json();

                        result.innerText =
                            "Report assigned successfully. Assignment ID: " +
                            assignment.id;

                        // Refresh dashboard
                        await loadReports();
                        await loadStats();

                    } catch (error) {

                        result.innerText =
                            "Could not connect to EcoSphere server.";

                        console.error(error);
                    }
                }


                async function loadPendingVerifications() {

                    const container =
                        document.getElementById("pendingVerifications");

                    if (!container) {
                        console.error(
                            "Element with id='pendingVerifications' not found."
                        );
                        return;
                    }

                    container.innerHTML = "Loading pending verifications...";

                    try {

                        // Get all assignments
                        const response = await fetch(
                            "http://localhost:8080/api/assignments"
                        );

                        if (!response.ok) {
                            throw new Error(
                                "Failed to load assignments"
                            );
                        }

                        const assignments =
                            await response.json();

                        const pending =
                            assignments.filter(
                                assignment =>
                                    assignment.status === "PENDING_VERIFICATION"
                            );

                        container.innerHTML = "";

                        if (pending.length === 0) {

                            container.innerHTML =
                                "<p>No tasks are waiting for verification.</p>";

                            return;
                        }

                        // Load report information for every pending assignment
                        for (const assignment of pending) {

                            try {

                                const reportResponse =
                                    await fetch(
                                        "http://localhost:8080/api/assignments/" +
                                        assignment.id +
                                        "/report"
                                    );

                                if (!reportResponse.ok) {
                                    continue;
                                }

                                const report =
                                    await reportResponse.json();


                                const beforeImage = getUploadedImageUrl(assignment.beforeImagePath);
                                const afterImage = getUploadedImageUrl(assignment.afterImagePath);

                                container.innerHTML +=

                                    "<div class='card verification-card'>" +

                                    "<h3>Report #" +
                                    report.id +
                                    "</h3>" +

                                    "<p><b>Assignment ID:</b> " +
                                    assignment.id +
                                    "</p>" +

                                    "<p><b>Worker ID:</b> " +
                                    assignment.workerId +
                                    "</p>" +

                                    "<p><b>Waste Type:</b> " +
                                    (report.wasteType || "Unknown") +
                                    "</p>" +

                                    "<p><b>Location:</b> " +
                                    (report.location || "Unknown") +
                                    "</p>" +

                                    "<p><b>Note:</b> " +
                                    (assignment.completionNote ||
                                        "No completion note") +
                                    "</p>" +

                                    "<p><b>Status:</b> " +
                                    "<span class='status-badge pending_verification'>" +
                                    assignment.status +
                                    "</span>" +
                                    "</p>" +

                                    "<div class='verification-images'>" +

                                    "<div>" +
                                    "<p><b>Before</b></p>" +

                                    (
                                        beforeImage
                                            ? "<img src='" +
                                            beforeImage +
                                            "' class='proof-image'>"
                                            : "<p>No image</p>"
                                    ) +

                                    "</div>" +

                                    "<div>" +
                                    "<p><b>After</b></p>" +

                                    (
                                        afterImage
                                            ? "<img src='" +
                                            afterImage +
                                            "' class='proof-image'>"
                                            : "<p>No image</p>"
                                    ) +

                                    "</div>" +

                                    "</div>" +

                                    "<div class='verification-actions'>" +

                                    "<button onclick='approveAssignment(" +
                                    assignment.id +
                                    ")'>" +
                                    "✓ Approve" +
                                    "</button>" +

                                    "<button onclick='rejectAssignment(" +
                                    assignment.id +
                                    ")'>" +
                                    "✕ Reject" +
                                    "</button>" +

                                    "</div>" +

                                    "</div>";

                            } catch (error) {

                                console.error(
                                    "Could not load report for assignment:",
                                    assignment.id,
                                    error
                                );
                            }
                        }

                    } catch (error) {

                        container.innerHTML =
                            "Could not connect to EcoSphere server.";

                        console.error(error);
                    }
                }

                async function approveAssignment(assignmentId) {

                    if (!confirm(
                        "Approve this work and mark the report as COMPLETED?"
                    )) {
                        return;
                    }

                    try {

                        const response = await fetch(
                            "http://localhost:8080/api/assignments/" +
                            assignmentId +
                            "/approve",
                            {
                                method: "PUT"
                            }
                        );

                        if (!response.ok) {

                            const errorText =
                                await response.text();

                            alert(
                                "Approval failed: " +
                                errorText
                            );

                            return;
                        }

                        alert(
                            "Work approved successfully."
                        );

                        await loadPendingVerifications();
                        await loadReports();
                        await loadStats();

                    } catch (error) {

                        alert(
                            "Could not connect to EcoSphere server."
                        );

                        console.error(error);
                    }
                }

                async function rejectAssignment(assignmentId) {

                    if (!confirm(
                        "Reject this work and send it back for correction?"
                    )) {
                        return;
                    }

                    try {

                        const response = await fetch(
                            "http://localhost:8080/api/assignments/" +
                            assignmentId +
                            "/reject",
                            {
                                method: "PUT"
                            }
                        );

                        if (!response.ok) {

                            const errorText =
                                await response.text();

                            alert(
                                "Rejection failed: " +
                                errorText
                            );

                            return;
                        }

                        alert(
                            "Work rejected. Worker must correct the task."
                        );

                        await loadPendingVerifications();
                        await loadReports();
                        await loadStats();

                    } catch (error) {

                        alert(
                            "Could not connect to EcoSphere server."
                        );

                        console.error(error);
                    }
                }

                async function loadStats() {

                    try {

                        const reportsResponse =
                            await fetch(
                                "http://localhost:8080/api/reports"
                            );

                        const workersResponse =
                            await fetch(
                                "http://localhost:8080/api/workers"
                            );

                        if (!reportsResponse.ok ||
                            !workersResponse.ok) {

                            throw new Error(
                                "Failed to load dashboard statistics"
                            );
                        }

                        const reports =
                            await reportsResponse.json();

                        const workers =
                            await workersResponse.json();

                        const completed =
                            reports.filter(
                                report =>
                                    report.status === "COMPLETED"
                            ).length;

                        const pending =
                            reports.length - completed;

                        const totalReports =
                            document.getElementById(
                                "totalReports"
                            );

                        const totalWorkers =
                            document.getElementById(
                                "totalWorkers"
                            );

                        const pendingReports =
                            document.getElementById(
                                "pendingReports"
                            );

                        const completedReports =
                            document.getElementById(
                                "completedReports"
                            );

                        if (totalReports) {

                            totalReports.innerText =
                                reports.length;
                        }

                        if (totalWorkers) {

                            totalWorkers.innerText =
                                workers.length;
                        }

                        if (pendingReports) {

                            pendingReports.innerText =
                                pending;
                        }

                        if (completedReports) {

                            completedReports.innerText =
                                completed;
                        }

                    } catch (error) {

                        console.error(
                            "Could not load statistics:",
                            error
                        );
                    }
                }


// Initial dashboard loading

                loadStats();

                loadReports();

                loadWorkers();

                loadPendingVerifications();


// Refresh statistics every 10 seconds

                // Refresh statistics every 10 seconds
                setInterval(() => {
                    loadStats();
                }, 10000);
