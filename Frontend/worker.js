async function loadAssignments() {
    const workerId = localStorage.getItem("workerId");
    const box = document.getElementById("assignments");

    box.innerText = "Loading assignments...";

    try {
        const res = await fetch(
            `http://localhost:8080/api/assignments/worker/${workerId}`
        );

        if (!res.ok) throw new Error("Failed to load assignments");

        const assignments = await res.json();
        box.innerHTML = "";

        if (!assignments.length) {
            box.innerText = "No assignments found.";
            return;
        }

        for (const a of assignments) {
            const res = await fetch(
                `http://localhost:8080/api/assignments/${a.id}/report`
            );

            if (!res.ok) continue;

            const r = await res.json();

            let actions = "";

            if (a.status === "ASSIGNED") {
                actions = `
                    <button onclick="updateStatus(${a.id},'IN_PROGRESS')">
                        Start Work
                    </button>`;
            }

            else if (a.status === "IN_PROGRESS") {
                actions = `
                    <div class="proof-form">
                        <h4>Submit Completion Proof</h4>

                        <label>Before Image</label>
                        <input type="file" id="before-${a.id}" accept="image/*">

                        <label>After Image</label>
                        <input type="file" id="after-${a.id}" accept="image/*">

                        <textarea id="note-${a.id}"
                            placeholder="Completion note..."></textarea>

                        <button onclick="submitProof(${a.id})">
                            Submit for Verification
                        </button>
                    </div>`;
            }

            else if (a.status === "PENDING_VERIFICATION") {
                actions = `<p>✓ Waiting for admin verification.</p>`;
            }

            else if (a.status === "WORK_REQUIRED") {
                actions = `
                    <p>⚠ Further work required.</p>
                    <button onclick="updateStatus(${a.id},'IN_PROGRESS')">
                        Resume Work
                    </button>`;
            }

            box.innerHTML += `
                <div class="card">

                    <img src="http://localhost:8080/api/reports/image/${
                r.imagePath.split("\\").pop()
            }" class="worker-report-image">

                    <h3>Assignment #${a.id}</h3>

                    <p><b>Report:</b> #${r.id}</p>
                    <p><b>Tracking Code:</b> ${r.hashCode || "N/A"}</p>
                    <p><b>Waste:</b> ${r.wasteType || "Unknown"}</p>
                    <p><b>Location:</b> ${r.location || "Unknown"}</p>
                    <p><b>Description:</b> ${r.description || "None"}</p>
                    <p><b>Status:</b> ${a.status}</p>

                    ${actions}

                </div>`;
        }

    } catch (error) {
        box.innerText = "Could not connect to EcoSphere server.";
        console.error(error);
    }
}


async function updateStatus(id, status) {
    try {
        const res = await fetch(
            `http://localhost:8080/api/assignments/${id}/status?status=${status}`,
            { method: "PUT" }
        );

        if (!res.ok) {
            alert("Could not update status.");
            return;
        }

        loadAssignments();

    } catch (error) {
        console.error(error);
        alert("Could not connect to EcoSphere server.");
    }
}


async function submitProof(id) {
    const before = document.getElementById(`before-${id}`);
    const after = document.getElementById(`after-${id}`);
    const note = document.getElementById(`note-${id}`);

    if (!before.files.length || !after.files.length) {
        alert("Both Before and After images are required.");
        return;
    }

    const data = new FormData();

    data.append("beforeImage", before.files[0]);
    data.append("afterImage", after.files[0]);
    data.append("completionNote", note.value);

    try {
        const res = await fetch(
            `http://localhost:8080/api/assignments/${id}/proof`,
            {
                method: "POST",
                body: data
            }
        );

        if (!res.ok) {
            alert("Proof submission failed.");
            return;
        }

        alert("Proof submitted. Waiting for admin verification.");
        loadAssignments();

    } catch (error) {
        console.error(error);
        alert("Could not connect to EcoSphere server.");
    }
}


function logout() {
    localStorage.removeItem("workerId");
}


if (localStorage.getItem("workerId")) {
    loadAssignments();
}