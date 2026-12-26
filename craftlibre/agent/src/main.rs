//! Agent playit.gg de CraftLibre.
//!
//! L'application Android fait elle-même la liaison du compte et la création des tunnels
//! (simples appels HTTPS). Ce programme ne s'occupe que du transport : il garde la connexion
//! avec playit.gg et relaie les joueurs vers le serveur Minecraft local.
//!
//! La clé secrète arrive par la variable d'environnement CRAFTLIBRE_PLAYIT_CLE (jamais en
//! argument, pour ne pas apparaître dans la liste des processus).
//!
//! Chaque ligne écrite sur la sortie standard est un objet JSON :
//!   {"etat":"connexion"} | {"etat":"connecte"} | {"etat":"erreur","message":"…"}
//!   {"etat":"tunnels","liste":[{"id","nom","adresse","actif","port_local"}],"attente":n,"compte":"guest"}

use std::sync::Arc;
use std::time::Duration;

use playit_agent_core::network::origin_lookup::OriginLookup;
use playit_agent_core::network::tcp::tcp_settings::TcpSettings;
use playit_agent_core::network::udp::udp_settings::UdpSettings;
use playit_agent_core::playit_agent::{PlayitAgent, PlayitAgentSettings};
use playit_api_client::PlayitApi;
use serde_json::{json, Value};
use tokio::io::AsyncReadExt;

const API: &str = "https://api.playit.gg";

fn dire(v: Value) {
    use std::io::Write;
    let mut out = std::io::stdout().lock();
    let _ = writeln!(out, "{v}");
    let _ = out.flush();
}

#[tokio::main(worker_threads = 2)]
async fn main() {
    let Ok(cle) = std::env::var("CRAFTLIBRE_PLAYIT_CLE") else {
        dire(json!({"etat":"erreur","message":"clé absente"}));
        std::process::exit(2);
    };

    // L'application garde notre entrée standard ouverte : si elle se ferme (appli tuée),
    // l'agent s'arrête aussi au lieu de rester orphelin.
    tokio::spawn(async {
        let mut tampon = [0u8; 64];
        let mut entree = tokio::io::stdin();
        while matches!(entree.read(&mut tampon).await, Ok(n) if n > 0) {}
        std::process::exit(0);
    });

    let lookup = Arc::new(OriginLookup::default());
    let api = PlayitApi::create(API.to_string(), Some(cle.clone()));

    // Rafraîchit la liste des tunnels : une création faite dans l'appli est prise en compte seule.
    {
        let lookup = lookup.clone();
        let api = api.clone();
        tokio::spawn(async move {
            let mut dernier = String::new();
            loop {
                match api.v1_agents_rundata().await {
                    Ok(donnees) => {
                        lookup.update_from_run_data(&donnees).await;
                        let brut = serde_json::to_value(&donnees).unwrap_or(Value::Null);
                        let etat = resumer(&brut);
                        let texte = etat.to_string();
                        if texte != dernier {
                            dernier = texte;
                            dire(etat);
                        }
                    }
                    Err(e) => dire(json!({"etat":"alerte","message":format!("{e:?}")})),
                }
                tokio::time::sleep(Duration::from_secs(5)).await;
            }
        });
    }

    let mut attente = 2u64;
    loop {
        dire(json!({"etat":"connexion"}));
        if let Ok(donnees) = api.v1_agents_rundata().await {
            lookup.update_from_run_data(&donnees).await;
        }
        let reglages = PlayitAgentSettings {
            api_url: API.to_string(),
            secret_key: cle.clone(),
            tcp_settings: TcpSettings::default(),
            udp_settings: UdpSettings::default(),
        };
        let essai = tokio::time::timeout(
            Duration::from_secs(30),
            PlayitAgent::new(reglages, lookup.clone()),
        )
        .await;
        match essai {
            Ok(Ok(agent)) => {
                attente = 2;
                dire(json!({"etat":"connecte"}));
                agent.run().await;
                dire(json!({"etat":"erreur","message":"connexion interrompue"}));
            }
            Ok(Err(e)) => dire(json!({"etat":"erreur","message":format!("{e:?}")})),
            Err(_) => dire(json!({"etat":"erreur","message":"délai dépassé"})),
        }
        tokio::time::sleep(Duration::from_secs(attente)).await;
        attente = (attente * 2).min(30);
    }
}

fn resumer(d: &Value) -> Value {
    let liste: Vec<Value> = d["tunnels"]
        .as_array()
        .map(|t| {
            t.iter()
                .map(|t| {
                    let port_local = t["agent_config"]["fields"]
                        .as_array()
                        .and_then(|c| c.iter().find(|c| c["name"] == "local_port"))
                        .and_then(|c| c["value"].as_str())
                        .and_then(|p| p.parse::<u16>().ok());
                    json!({
                        "id": t["id"],
                        "nom": t["name"],
                        "adresse": t["display_address"],
                        "actif": t["disabled_reason"].is_null(),
                        "port_local": port_local,
                    })
                })
                .collect()
        })
        .unwrap_or_default();
    json!({
        "etat": "tunnels",
        "liste": liste,
        "attente": d["pending"].as_array().map(|p| p.len()).unwrap_or(0),
        "compte": d["permissions"]["account_status"],
    })
}
