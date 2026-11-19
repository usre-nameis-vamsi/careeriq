const { Client } = require('pg');
const client = new Client({
    host: process.env.DB_HOST || 'localhost',
    port: parseInt(process.env.DB_PORT || '5432', 10),
    database: process.env.DB_NAME || 'careeriq_db',
    user: process.env.DB_USERNAME || 'postgres',
    password: process.env.DB_PASSWORD || ''
});

async function run() {
    await client.connect();
    const res = await client.query("SELECT table_name FROM information_schema.tables WHERE table_schema = 'public' ORDER BY table_name;");
    console.log('Tables:', res.rows.map(r => r.table_name));
    await client.end();
}

run().catch(console.error);
