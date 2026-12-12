const express = require('express');
const fs = require('fs').promises;
const path = require('path');
const app = express();
const PORT = 3000;

// Middleware
app.use(express.json());
app.use(express.static('public')); // Serves your HTML file

const DATA_DIR = path.join(__dirname, 'data');

// Ensure data directory exists
async function init() {
    try { await fs.mkdir(DATA_DIR); } catch (e) {}
}
init();

// GET: Load a specific file
app.get('/api/load/:filename', async (req, res) => {
    try {
        const filePath = path.join(DATA_DIR, req.params.filename);
        const data = await fs.readFile(filePath, 'utf8');
        res.json(JSON.parse(data));
    } catch (error) {
        res.status(404).json({ error: "File not found" });
    }
});

// POST: Save data to a file
app.post('/api/save', async (req, res) => {
    try {
        const { filename, content } = req.body;
        const filePath = path.join(DATA_DIR, filename);
        // Pretty-print JSON for readability
        await fs.writeFile(filePath, JSON.stringify(content, null, 2));
        res.json({ success: true });
    } catch (error) {
        res.status(500).json({ error: "Failed to save file" });
    }
});

app.listen(PORT, '0.0.0.0', () => {
    console.log(`Editor running at http://<your-pi-ip>:${PORT}`);
});
