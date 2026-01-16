package com.example.demo11;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;

import java.util.*;

/**
 * ChromaEscape - Professional Edition
 * Full-featured game with achievements, combos, bosses, upgrades, and more!
 */
public class ChromaEscapePro extends Application {

    private static final int WIDTH = 1000;
    private static final int HEIGHT = 750;
    private static final int PLAYER_SIZE = 30;

    // Game state
    private GameState gameState;
    private DifficultyMode difficulty;
    private Player player;
    private Boss currentBoss;
    private List<ColorOrb> colorOrbs;
    private List<Enemy> enemies;
    private List<PowerUp> powerUps;
    private List<Particle> particles;
    private List<Obstacle> obstacles;
    private Random random;
    private Set<KeyCode> pressedKeys;

    // Game progression
    private int score;
    private int totalScore; // Lifetime score for upgrades
    private int highScore;
    private int currentLevel;
    private double worldSaturation;
    private double difficultyMultiplier;
    private boolean isPaused;

    // Advanced systems
    private int comboCount;
    private double comboTimer;
    private int longestCombo;
    private double dashCooldown;
    private double specialAbilityCooldown;
    private Map<String, Achievement> achievements;
    private Map<String, Integer> upgrades;
    private int currency; // For shop

    // Menu/UI state
    private double menuAnimationTime;
    private int selectedMenuItem;
    private int selectedShopItem;
    private int selectedDifficulty;
    private String[] mainMenuItems = {"START GAME", "UPGRADES SHOP", "ACHIEVEMENTS", "DIFFICULTY", "INSTRUCTIONS", "QUIT"};
    private String[] difficultyNames = {"EASY", "NORMAL", "HARD", "NIGHTMARE"};

    // Level system
    private int levelThreshold = 500;
    private boolean levelTransition;
    private double transitionTimer;
    private boolean bossLevel;

    enum GameState {
        MAIN_MENU,
        DIFFICULTY_SELECT,
        SHOP,
        ACHIEVEMENTS_SCREEN,
        INSTRUCTIONS,
        PLAYING,
        PAUSED,
        LEVEL_COMPLETE,
        BOSS_FIGHT,
        GAME_OVER
    }

    enum DifficultyMode {
        EASY(0.7, 1.5),
        NORMAL(1.0, 1.0),
        HARD(1.3, 0.8),
        NIGHTMARE(1.8, 0.6);

        final double enemyMultiplier;
        final double orbMultiplier;

        DifficultyMode(double enemyMult, double orbMult) {
            this.enemyMultiplier = enemyMult;
            this.orbMultiplier = orbMult;
        }
    }

    @Override
    public void start(Stage primaryStage) {
        Canvas canvas = new Canvas(WIDTH, HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();

        StackPane root = new StackPane(canvas);
        Scene scene = new Scene(root, WIDTH, HEIGHT);

        initGame();

        pressedKeys = new HashSet<>();
        scene.setOnKeyPressed(e -> handleKeyPress(e.getCode()));
        scene.setOnKeyReleased(e -> pressedKeys.remove(e.getCode()));

        new AnimationTimer() {
            private long lastUpdate = 0;

            @Override
            public void handle(long now) {
                if (lastUpdate == 0) {
                    lastUpdate = now;
                    return;
                }

                double deltaTime = (now - lastUpdate) / 1_000_000_000.0;
                lastUpdate = now;

                update(deltaTime);
                render(gc);
            }
        }.start();

        primaryStage.setTitle("ChromaEscape - Professional Edition");
        primaryStage.setScene(scene);
        primaryStage.setResizable(false);
        primaryStage.show();
    }

    private void initGame() {
        gameState = GameState.MAIN_MENU;
        difficulty = DifficultyMode.NORMAL;
        random = new Random();
        menuAnimationTime = 0;
        selectedMenuItem = 0;
        selectedShopItem = 0;
        selectedDifficulty = 1;
        highScore = 0;
        currency = 0;
        totalScore = 0;

        initAchievements();
        initUpgrades();
        resetLevel();
    }

    private void initAchievements() {
        achievements = new LinkedHashMap<>();
        achievements.put("first_blood", new Achievement("First Blood", "Collect your first orb", false));
        achievements.put("combo_5", new Achievement("Combo Master", "Achieve a 5x combo", false));
        achievements.put("combo_10", new Achievement("Combo Legend", "Achieve a 10x combo", false));
        achievements.put("level_5", new Achievement("Survivor", "Reach level 5", false));
        achievements.put("level_10", new Achievement("Champion", "Reach level 10", false));
        achievements.put("boss_defeat", new Achievement("Boss Slayer", "Defeat a boss", false));
        achievements.put("score_1000", new Achievement("Rising Star", "Score 1000 points", false));
        achievements.put("score_5000", new Achievement("Pro Gamer", "Score 5000 points", false));
        achievements.put("perfect_dash", new Achievement("Untouchable", "Dash through 3 enemies", false));
        achievements.put("collector", new Achievement("Collector", "Use all 3 power-up types", false));
    }

    private void initUpgrades() {
        upgrades = new LinkedHashMap<>();
        upgrades.put("max_health", 0); // Increases max saturation
        upgrades.put("speed", 0); // Increases base speed
        upgrades.put("magnet_range", 0); // Auto-collect nearby orbs
        upgrades.put("dash_upgrade", 0); // Reduces dash cooldown
        upgrades.put("shield_duration", 0); // Longer shield
        upgrades.put("starting_shield", 0); // Start with shield
    }

    private void resetLevel() {
        player = new Player(WIDTH / 2, HEIGHT / 2);
        colorOrbs = new ArrayList<>();
        enemies = new ArrayList<>();
        powerUps = new ArrayList<>();
        particles = new ArrayList<>();
        obstacles = new ArrayList<>();
        currentBoss = null;

        if (gameState == GameState.MAIN_MENU) {
            score = 0;
            currentLevel = 1;
            comboCount = 0;
            comboTimer = 0;
        }

        worldSaturation = 1.0;
        difficultyMultiplier = 1.0 + (currentLevel - 1) * 0.2;
        isPaused = false;
        levelTransition = false;
        transitionTimer = 0;
        bossLevel = false;
        dashCooldown = 0;
        specialAbilityCooldown = 0;

        // Apply upgrades
        if (upgrades.get("starting_shield") > 0) {
            player.shieldTime = 3.0 + upgrades.get("starting_shield");
        }

        // Check for boss level (every 5 levels)
        if (currentLevel % 5 == 0 && currentLevel > 0) {
            bossLevel = true;
            spawnBoss();
        } else {
            spawnInitialEntities();
        }
    }

    private void spawnInitialEntities() {
        int orbCount = Math.min(10 + currentLevel, 20);
        for (int i = 0; i < orbCount; i++) {
            spawnColorOrb();
        }

        int enemyCount = Math.min(3 + currentLevel / 2, 8);
        for (int i = 0; i < enemyCount; i++) {
            spawnEnemy();
        }

        // Spawn obstacles in higher levels
        if (currentLevel >= 3) {
            int obstacleCount = Math.min(currentLevel - 2, 8);
            for (int i = 0; i < obstacleCount; i++) {
                spawnObstacle();
            }
        }
    }

    private void spawnBoss() {
        currentBoss = new Boss(WIDTH / 2, 100, currentLevel);
        gameState = GameState.BOSS_FIGHT;

        // Spawn some orbs for healing
        for (int i = 0; i < 5; i++) {
            spawnColorOrb();
        }
    }

    private void handleKeyPress(KeyCode code) {
        pressedKeys.add(code);

        switch (gameState) {
            case MAIN_MENU:
                handleMainMenuInput(code);
                break;
            case DIFFICULTY_SELECT:
                handleDifficultyInput(code);
                break;
            case SHOP:
                handleShopInput(code);
                break;
            case ACHIEVEMENTS_SCREEN:
                if (code == KeyCode.ESCAPE || code == KeyCode.ENTER) {
                    gameState = GameState.MAIN_MENU;
                }
                break;
            case INSTRUCTIONS:
                if (code == KeyCode.ESCAPE || code == KeyCode.ENTER) {
                    gameState = GameState.MAIN_MENU;
                }
                break;
            case PLAYING:
            case BOSS_FIGHT:
                handleGameplayInput(code);
                break;
            case PAUSED:
                handlePauseInput(code);
                break;
            case LEVEL_COMPLETE:
                if (code == KeyCode.SPACE || code == KeyCode.ENTER) {
                    currentLevel++;
                    resetLevel();
                    gameState = GameState.PLAYING;
                }
                break;
            case GAME_OVER:
                handleGameOverInput(code);
                break;
        }
    }

    private void handleMainMenuInput(KeyCode code) {
        if (code == KeyCode.UP || code == KeyCode.W) {
            selectedMenuItem = (selectedMenuItem - 1 + mainMenuItems.length) % mainMenuItems.length;
        } else if (code == KeyCode.DOWN || code == KeyCode.S) {
            selectedMenuItem = (selectedMenuItem + 1) % mainMenuItems.length;
        } else if (code == KeyCode.ENTER || code == KeyCode.SPACE) {
            switch (selectedMenuItem) {
                case 0: // Start Game
                    currentLevel = 1;
                    score = 0;
                    comboCount = 0;
                    longestCombo = 0;
                    resetLevel();
                    gameState = GameState.PLAYING;
                    break;
                case 1: // Shop
                    gameState = GameState.SHOP;
                    break;
                case 2: // Achievements
                    gameState = GameState.ACHIEVEMENTS_SCREEN;
                    break;
                case 3: // Difficulty
                    gameState = GameState.DIFFICULTY_SELECT;
                    break;
                case 4: // Instructions
                    gameState = GameState.INSTRUCTIONS;
                    break;
                case 5: // Quit
                    System.exit(0);
                    break;
            }
        }
    }

    private void handleDifficultyInput(KeyCode code) {
        if (code == KeyCode.LEFT || code == KeyCode.A) {
            selectedDifficulty = (selectedDifficulty - 1 + difficultyNames.length) % difficultyNames.length;
        } else if (code == KeyCode.RIGHT || code == KeyCode.D) {
            selectedDifficulty = (selectedDifficulty + 1) % difficultyNames.length;
        } else if (code == KeyCode.ENTER || code == KeyCode.SPACE) {
            difficulty = DifficultyMode.values()[selectedDifficulty];
            gameState = GameState.MAIN_MENU;
        } else if (code == KeyCode.ESCAPE) {
            gameState = GameState.MAIN_MENU;
        }
    }

    private void handleShopInput(KeyCode code) {
        if (code == KeyCode.UP || code == KeyCode.W) {
            selectedShopItem = Math.max(0, selectedShopItem - 1);
        } else if (code == KeyCode.DOWN || code == KeyCode.S) {
            selectedShopItem = Math.min(upgrades.size() - 1, selectedShopItem + 1);
        } else if (code == KeyCode.ENTER || code == KeyCode.SPACE) {
            purchaseUpgrade(selectedShopItem);
        } else if (code == KeyCode.ESCAPE) {
            gameState = GameState.MAIN_MENU;
        }
    }

    private void handleGameplayInput(KeyCode code) {
        if (code == KeyCode.ESCAPE) {
            isPaused = !isPaused;
            gameState = isPaused ? GameState.PAUSED :
                    (bossLevel ? GameState.BOSS_FIGHT : GameState.PLAYING);
        } else if (code == KeyCode.SHIFT && dashCooldown <= 0) {
            performDash();
        } else if (code == KeyCode.SPACE && specialAbilityCooldown <= 0) {
            performSpecialAbility();
        }
    }

    private void handlePauseInput(KeyCode code) {
        if (code == KeyCode.ESCAPE) {
            isPaused = false;
            gameState = bossLevel ? GameState.BOSS_FIGHT : GameState.PLAYING;
        } else if (code == KeyCode.Q) {
            gameState = GameState.MAIN_MENU;
        }
    }

    private void handleGameOverInput(KeyCode code) {
        if (code == KeyCode.SPACE) {
            currentLevel = 1;
            score = 0;
            resetLevel();
            gameState = GameState.PLAYING;
        } else if (code == KeyCode.ESCAPE) {
            gameState = GameState.MAIN_MENU;
        }
    }

    private void performDash() {
        double dashCooldownBase = 3.0 - upgrades.get("dash_upgrade") * 0.5;
        dashCooldown = Math.max(1.0, dashCooldownBase);
        player.isDashing = true;
        player.dashTime = 0.3;

        // Dash direction based on input
        double dx = 0, dy = 0;
        if (pressedKeys.contains(KeyCode.W) || pressedKeys.contains(KeyCode.UP)) dy = -1;
        if (pressedKeys.contains(KeyCode.S) || pressedKeys.contains(KeyCode.DOWN)) dy = 1;
        if (pressedKeys.contains(KeyCode.A) || pressedKeys.contains(KeyCode.LEFT)) dx = -1;
        if (pressedKeys.contains(KeyCode.D) || pressedKeys.contains(KeyCode.RIGHT)) dx = 1;

        if (dx == 0 && dy == 0) dy = -1; // Default dash up

        double len = Math.sqrt(dx * dx + dy * dy);
        player.dashDx = (dx / len) * 500;
        player.dashDy = (dy / len) * 500;
        player.dashEnemiesHit = 0;
    }

    private void performSpecialAbility() {
        specialAbilityCooldown = 8.0;

        // Color Blast - pushes enemies away and collects nearby orbs
        createParticles(player.x, player.y, Color.hsb(player.hue, 1.0, 1.0), 50);

        // Push enemies
        for (Enemy enemy : enemies) {
            double dist = distance(player.x, player.y, enemy.x, enemy.y);
            if (dist < 200 && dist > 0) {
                double dx = enemy.x - player.x;
                double dy = enemy.y - player.y;
                enemy.x += (dx / dist) * 100;
                enemy.y += (dy / dist) * 100;
            }
        }

        // Collect nearby orbs
        List<ColorOrb> orbsToRemove = new ArrayList<>();
        for (ColorOrb orb : colorOrbs) {
            if (distance(player.x, player.y, orb.x, orb.y) < 150) {
                player.saturation = Math.min(1.0, player.saturation + 0.1);
                score += 15 * currentLevel;
                comboCount++;
                orbsToRemove.add(orb);
            }
        }
        colorOrbs.removeAll(orbsToRemove);
    }

    private void purchaseUpgrade(int index) {
        String[] upgradeKeys = upgrades.keySet().toArray(new String[0]);
        String key = upgradeKeys[index];
        int currentLevel = upgrades.get(key);
        int cost = (currentLevel + 1) * 100;

        if (currency >= cost && currentLevel < 5) {
            currency -= cost;
            upgrades.put(key, currentLevel + 1);
        }
    }

    private void update(double dt) {
        menuAnimationTime += dt;

        if (gameState == GameState.PLAYING || gameState == GameState.BOSS_FIGHT) {
            updateGameplay(dt);
        } else if (gameState == GameState.LEVEL_COMPLETE) {
            transitionTimer += dt;
        }

        particles.removeIf(p -> {
            p.update(dt);
            return p.life <= 0;
        });

        // Update cooldowns
        dashCooldown = Math.max(0, dashCooldown - dt);
        specialAbilityCooldown = Math.max(0, specialAbilityCooldown - dt);
        comboTimer = Math.max(0, comboTimer - dt);
        if (comboTimer <= 0 && comboCount > 0) {
            if (comboCount > longestCombo) {
                longestCombo = comboCount;
            }
            comboCount = 0;
        }
    }

    private void updateGameplay(double dt) {
        // Player dash
        if (player.isDashing) {
            player.dashTime -= dt;
            if (player.dashTime <= 0) {
                player.isDashing = false;

                // Achievement check
                if (player.dashEnemiesHit >= 3) {
                    unlockAchievement("perfect_dash");
                }
            } else {
                player.x += player.dashDx * dt;
                player.y += player.dashDy * dt;
                player.x = Math.max(PLAYER_SIZE, Math.min(WIDTH - PLAYER_SIZE, player.x));
                player.y = Math.max(PLAYER_SIZE, Math.min(HEIGHT - PLAYER_SIZE, player.y));

                // Dash through enemies
                enemies.removeIf(enemy -> {
                    if (distance(player.x, player.y, enemy.x, enemy.y) < PLAYER_SIZE + enemy.size) {
                        score += 50;
                        player.dashEnemiesHit++;
                        createParticles(enemy.x, enemy.y, Color.GRAY, 8);
                        return true;
                    }
                    return false;
                });

                createParticles(player.x, player.y, Color.hsb(player.hue, 0.8, 1.0), 2);
                return; // Skip normal movement during dash
            }
        }

        // Normal player movement
        double baseSpeed = 200 + upgrades.get("speed") * 30;
        double speed = (baseSpeed + player.speedBoost) * dt;

        if (pressedKeys.contains(KeyCode.W) || pressedKeys.contains(KeyCode.UP)) {
            player.y = Math.max(PLAYER_SIZE, player.y - speed);
        }
        if (pressedKeys.contains(KeyCode.S) || pressedKeys.contains(KeyCode.DOWN)) {
            player.y = Math.min(HEIGHT - PLAYER_SIZE, player.y + speed);
        }
        if (pressedKeys.contains(KeyCode.A) || pressedKeys.contains(KeyCode.LEFT)) {
            player.x = Math.max(PLAYER_SIZE, player.x - speed);
        }
        if (pressedKeys.contains(KeyCode.D) || pressedKeys.contains(KeyCode.RIGHT)) {
            player.x = Math.min(WIDTH - PLAYER_SIZE, player.x + speed);
        }

        // Check obstacle collision
        for (Obstacle obs : obstacles) {
            if (distance(player.x, player.y, obs.x, obs.y) < PLAYER_SIZE + obs.size) {
                // Push player away
                double dx = player.x - obs.x;
                double dy = player.y - obs.y;
                double dist = Math.sqrt(dx * dx + dy * dy);
                if (dist > 0) {
                    player.x = obs.x + (dx / dist) * (PLAYER_SIZE + obs.size);
                    player.y = obs.y + (dy / dist) * (PLAYER_SIZE + obs.size);
                }
            }
        }

        // Update player effects
        player.speedBoost = Math.max(0, player.speedBoost - 50 * dt);
        player.shieldTime = Math.max(0, player.shieldTime - dt);
        player.magnetTime = Math.max(0, player.magnetTime - dt);

        // Auto-magnet upgrade
        double magnetRange = 50 + upgrades.get("magnet_range") * 20;

        // Player saturation
        double drainRate = player.shieldTime > 0 ? 0.02 : 0.04;
        player.saturation -= drainRate * dt * difficultyMultiplier * difficulty.enemyMultiplier;
        player.saturation = Math.max(0.0, player.saturation);

        if (player.saturation <= 0) {
            gameState = GameState.GAME_OVER;
            highScore = Math.max(highScore, score);
            totalScore += score;
            currency += score / 10;
            checkAchievements();
            return;
        }

        // World effects
        worldSaturation -= 0.012 * dt;
        worldSaturation = Math.max(0.3, worldSaturation);
        difficultyMultiplier += 0.006 * dt;

        // Update color orbs
        List<ColorOrb> orbsToRemove = new ArrayList<>();
        for (ColorOrb orb : colorOrbs) {
            // Magnet effects
            boolean attracted = player.magnetTime > 0;
            double checkRange = attracted ? 150 : magnetRange;

            double dist = distance(player.x, player.y, orb.x, orb.y);
            if (dist < checkRange && dist > 0) {
                double dx = player.x - orb.x;
                double dy = player.y - orb.y;
                orb.x += (dx / dist) * 100 * dt;
                orb.y += (dy / dist) * 100 * dt;
            }

            if (dist < PLAYER_SIZE + orb.size) {
                player.saturation = Math.min(1.0 + upgrades.get("max_health") * 0.1,
                        player.saturation + (0.15 * difficulty.orbMultiplier));
                int points = (int)(10 * currentLevel * (1 + comboCount * 0.1));
                score += points;
                comboCount++;
                comboTimer = 2.0;
                createParticles(orb.x, orb.y, orb.color, 5);
                orbsToRemove.add(orb);

                // Achievement
                if (score >= 10) unlockAchievement("first_blood");
            }
        }
        colorOrbs.removeAll(orbsToRemove);

        // Maintain orb count
        int maxOrbs = Math.min(10 + currentLevel, 20);
        while (colorOrbs.size() < maxOrbs) {
            spawnColorOrb();
        }

        // Update power-ups
        powerUps.removeIf(powerUp -> {
            if (distance(player.x, player.y, powerUp.x, powerUp.y) < PLAYER_SIZE + powerUp.size) {
                applyPowerUp(powerUp);
                createParticles(powerUp.x, powerUp.y, powerUp.color, 8);
                return true;
            }
            powerUp.lifetime -= dt;
            return powerUp.lifetime <= 0;
        });

        if (random.nextDouble() < 0.08 * dt && powerUps.size() < 3) {
            spawnPowerUp();
        }

        // Boss fight logic
        if (bossLevel && currentBoss != null) {
            updateBoss(dt);
        } else {
            // Normal enemy updates
            updateEnemies(dt);
        }

        // Check combo achievements
        if (comboCount >= 5) unlockAchievement("combo_5");
        if (comboCount >= 10) unlockAchievement("combo_10");

        // Check level completion
        if (!bossLevel && score >= levelThreshold * currentLevel) {
            gameState = GameState.LEVEL_COMPLETE;
            transitionTimer = 0;
            currency += 50;
            createParticles(WIDTH / 2, HEIGHT / 2, Color.GOLD, 30);
            checkAchievements();
        }
    }

    private void updateBoss(double dt) {
        if (currentBoss == null) return;

        currentBoss.attackTimer -= dt;
        currentBoss.phaseTimer += dt;

        // Boss movement pattern
        if (currentBoss.phaseTimer < 5) {
            // Chase phase
            double dx = player.x - currentBoss.x;
            double dy = player.y - currentBoss.y;
            double dist = Math.sqrt(dx * dx + dy * dy);
            if (dist > 0) {
                currentBoss.x += (dx / dist) * currentBoss.speed * dt;
                currentBoss.y += (dy / dist) * currentBoss.speed * dt;
            }
        } else if (currentBoss.phaseTimer < 8) {
            // Circle phase
            currentBoss.angle += dt * 2;
            currentBoss.x = WIDTH / 2 + Math.cos(currentBoss.angle) * 200;
            currentBoss.y = HEIGHT / 2 + Math.sin(currentBoss.angle) * 150;
        } else {
            currentBoss.phaseTimer = 0;
        }

        // Boss attacks
        if (currentBoss.attackTimer <= 0) {
            currentBoss.attackTimer = 2.0;
            spawnBossAttack();
        }

        // Check collision with player
        if (!player.isDashing && player.shieldTime <= 0) {
            if (distance(player.x, player.y, currentBoss.x, currentBoss.y) <
                    PLAYER_SIZE + currentBoss.size) {
                player.saturation -= 0.5 * dt;
                player.saturation = Math.max(0, player.saturation);
            }
        }

        // Boss takes damage from dash
        if (player.isDashing && distance(player.x, player.y, currentBoss.x, currentBoss.y) <
                PLAYER_SIZE + currentBoss.size) {
            currentBoss.health -= 10;
            score += 100;
            createParticles(currentBoss.x, currentBoss.y, Color.RED, 15);
        }

        // Check boss defeat
        if (currentBoss.health <= 0) {
            score += 1000;
            currency += 200;
            unlockAchievement("boss_defeat");
            createParticles(currentBoss.x, currentBoss.y, Color.GOLD, 50);
            gameState = GameState.LEVEL_COMPLETE;
            transitionTimer = 0;
            bossLevel = false;
            currentBoss = null;
        }
    }

    private void spawnBossAttack() {
        // Spawn gray projectiles toward player
        for (int i = 0; i < 8; i++) {
            double angle = (Math.PI * 2 / 8) * i;
            Enemy projectile = new Enemy(currentBoss.x, currentBoss.y, EnemyType.PROJECTILE);
            projectile.vx = Math.cos(angle) * 150;
            projectile.vy = Math.sin(angle) * 150;
            enemies.add(projectile);
        }
    }

    private void updateEnemies(double dt) {
        for (Enemy enemy : enemies) {
            if (enemy.type == EnemyType.PROJECTILE) {
                enemy.x += enemy.vx * dt;
                enemy.y += enemy.vy * dt;
                enemy.lifetime -= dt;
            } else {
                double dx = player.x - enemy.x;
                double dy = player.y - enemy.y;
                double dist = Math.sqrt(dx * dx + dy * dy);

                // Different enemy behaviors
                double moveSpeed = enemy.speed * difficulty.enemyMultiplier;
                if (enemy.type == EnemyType.FAST) {
                    moveSpeed *= 1.5;
                } else if (enemy.type == EnemyType.TANK) {
                    moveSpeed *= 0.7;
                }

                if (dist > 0 && enemy.type != EnemyType.TURRET) {
                    enemy.x += (dx / dist) * moveSpeed * dt * difficultyMultiplier;
                    enemy.y += (dy / dist) * moveSpeed * dt * difficultyMultiplier;
                }

                // Turret shoots projectiles
                if (enemy.type == EnemyType.TURRET) {
                    enemy.shootTimer -= dt;
                    if (enemy.shootTimer <= 0) {
                        enemy.shootTimer = 3.0;
                        if (dist > 0) {
                            Enemy projectile = new Enemy(enemy.x, enemy.y, EnemyType.PROJECTILE);
                            projectile.vx = (dx / dist) * 100;
                            projectile.vy = (dy / dist) * 100;
                            enemies.add(projectile);
                        }
                    }
                }
            }

            // Check collision
            if (distance(player.x, player.y, enemy.x, enemy.y) < PLAYER_SIZE + enemy.size) {
                if (player.shieldTime > 0 || player.isDashing) {
                    score += 50;
                    createParticles(enemy.x, enemy.y, Color.GOLD, 10);
                    enemies.remove(enemy);
                    break;
                } else {
                    double damage = enemy.type == EnemyType.TANK ? 0.4 : 0.25;
                    player.saturation -= damage * dt;
                    player.saturation = Math.max(0.0, player.saturation);
                }
            }
        }

        // Remove out-of-bounds or expired enemies
        enemies.removeIf(e -> e.x < -50 || e.x > WIDTH + 50 ||
                e.y < -50 || e.y > HEIGHT + 50 ||
                (e.type == EnemyType.PROJECTILE && e.lifetime <= 0));

        // Spawn new enemies
        if (!bossLevel && random.nextDouble() < 0.08 * dt * difficultyMultiplier) {
            if (enemies.size() < Math.min(6 + currentLevel, 15)) {
                spawnEnemy();
            }
        }
    }

    private void checkAchievements() {
        if (comboCount >= 5) unlockAchievement("combo_5");
        if (comboCount >= 10) unlockAchievement("combo_10");
        if (currentLevel >= 5) unlockAchievement("level_5");
        if (currentLevel >= 10) unlockAchievement("level_10");
        if (score >= 1000) unlockAchievement("score_1000");
        if (score >= 5000) unlockAchievement("score_5000");
    }

    private void unlockAchievement(String key) {
        Achievement ach = achievements.get(key);
        if (ach != null && !ach.unlocked) {
            ach.unlocked = true;
            currency += 50; // Bonus currency
            // Visual feedback
            createParticles(WIDTH / 2, 100, Color.GOLD, 20);
        }
    }

    private void render(GraphicsContext gc) {
        switch (gameState) {
            case MAIN_MENU:
                renderMainMenu(gc);
                break;
            case DIFFICULTY_SELECT:
                renderDifficultySelect(gc);
                break;
            case SHOP:
                renderShop(gc);
                break;
            case ACHIEVEMENTS_SCREEN:
                renderAchievements(gc);
                break;
            case INSTRUCTIONS:
                renderInstructions(gc);
                break;
            case PLAYING:
            case BOSS_FIGHT:
                renderGame(gc);
                break;
            case PAUSED:
                renderGame(gc);
                renderPauseMenu(gc);
                break;
            case LEVEL_COMPLETE:
                renderGame(gc);
                renderLevelComplete(gc);
                break;
            case GAME_OVER:
                renderGame(gc);
                renderGameOver(gc);
                break;
        }
    }

    private void renderMainMenu(GraphicsContext gc) {
        double hue1 = (menuAnimationTime * 20) % 360;
        double hue2 = (hue1 + 180) % 360;

        for (int y = 0; y < HEIGHT; y += 2) {
            double ratio = (double) y / HEIGHT;
            Color c = Color.hsb(hue1 + (hue2 - hue1) * ratio, 0.6, 0.2);
            gc.setFill(c);
            gc.fillRect(0, y, WIDTH, 2);
        }

        for (int i = 0; i < 60; i++) {
            double x = (i * 123 + menuAnimationTime * 30) % WIDTH;
            double y = (i * 456 + menuAnimationTime * 20) % HEIGHT;
            double hue = (i * 30 + menuAnimationTime * 40) % 360;
            gc.setFill(Color.hsb(hue, 0.8, 0.8, 0.3));
            gc.fillOval(x, y, 8, 8);
        }

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 72));
        double titlePulse = Math.sin(menuAnimationTime * 2) * 10;

        gc.setFill(Color.rgb(0, 0, 0, 0.5));
        gc.fillText("CHROMA", WIDTH / 2 - 145, 120 + titlePulse + 5);
        gc.fillText("ESCAPE", WIDTH / 2 - 145, 200 + titlePulse + 5);

        gc.setFill(Color.hsb(hue1, 1.0, 1.0));
        gc.fillText("CHROMA", WIDTH / 2 - 150, 120 + titlePulse);
        gc.setFill(Color.hsb(hue2, 1.0, 1.0));
        gc.fillText("ESCAPE", WIDTH / 2 - 150, 200 + titlePulse);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 18));
        gc.setFill(Color.GOLD);
        gc.fillText("★ PROFESSIONAL EDITION ★", WIDTH / 2 - 140, 230 + titlePulse);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        for (int i = 0; i < mainMenuItems.length; i++) {
            double yPos = 320 + i * 50;
            boolean isSelected = i == selectedMenuItem;

            if (isSelected) {
                double pulse = Math.sin(menuAnimationTime * 5) * 5;
                gc.setFill(Color.hsb(hue1, 1.0, 1.0));
                gc.fillText("▶ " + mainMenuItems[i] + " ◀", WIDTH / 2 - 120 + pulse, yPos);
            } else {
                gc.setFill(Color.rgb(150, 150, 150));
                gc.fillText(mainMenuItems[i], WIDTH / 2 - 100, yPos);
            }
        }

        // Stats display
        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 16));
        gc.setFill(Color.WHITE);
        gc.fillText("High Score: " + highScore, 20, HEIGHT - 60);
        gc.fillText("Currency: " + currency, 20, HEIGHT - 40);
        gc.fillText("Total Score: " + totalScore, 20, HEIGHT - 20);

        gc.fillText("↑↓ Navigate  |  ENTER Select", WIDTH / 2 - 130, HEIGHT - 20);
    }

    private void renderDifficultySelect(GraphicsContext gc) {
        gc.setFill(Color.rgb(15, 15, 25));
        gc.fillRect(0, 0, WIDTH, HEIGHT);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 48));
        gc.setFill(Color.hsb(180, 0.8, 1.0));
        gc.fillText("SELECT DIFFICULTY", WIDTH / 2 - 220, 100);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 36));
        for (int i = 0; i < difficultyNames.length; i++) {
            double xPos = WIDTH / 2 - 350 + i * 180;
            boolean isSelected = i == selectedDifficulty;

            Color boxColor = isSelected ? Color.hsb(60, 0.8, 0.8) : Color.rgb(60, 60, 60);
            gc.setFill(boxColor);
            gc.fillRoundRect(xPos, 200, 150, 300, 15, 15);

            gc.setFill(Color.WHITE);
            gc.fillText(difficultyNames[i], xPos + 20, 250);

            gc.setFont(Font.font("Arial", FontWeight.NORMAL, 16));
            DifficultyMode mode = DifficultyMode.values()[i];
            gc.fillText("Enemies: " + (int)(mode.enemyMultiplier * 100) + "%", xPos + 20, 300);
            gc.fillText("Orbs: " + (int)(mode.orbMultiplier * 100) + "%", xPos + 20, 330);

            String desc = i == 0 ? "Relaxed\nExperience" :
                    i == 1 ? "Balanced\nChallenge" :
                            i == 2 ? "Intense\nGameplay" : "For\nExperts\nOnly";
            String[] lines = desc.split("\n");
            int y = 380;
            for (String line : lines) {
                gc.fillText(line, xPos + 20, y);
                y += 25;
            }

            gc.setFont(Font.font("Arial", FontWeight.BOLD, 36));
        }

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 20));
        gc.setFill(Color.WHITE);
        gc.fillText("←→ Select  |  ENTER Confirm  |  ESC Back", WIDTH / 2 - 220, HEIGHT - 40);
    }

    private void renderShop(GraphicsContext gc) {
        gc.setFill(Color.rgb(10, 10, 20));
        gc.fillRect(0, 0, WIDTH, HEIGHT);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 48));
        gc.setFill(Color.hsb(60, 0.9, 1.0));
        gc.fillText("UPGRADES SHOP", WIDTH / 2 - 200, 80);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 24));
        gc.setFill(Color.GOLD);
        gc.fillText("Currency: " + currency, WIDTH / 2 - 80, 130);

        String[] upgradeNames = {"Max Health +10%", "Speed +15%", "Magnet Range +20",
                "Dash Cooldown -0.5s", "Shield Duration +1s", "Start With Shield"};
        String[] upgradeDescs = {"Increase max saturation", "Move faster",
                "Auto-collect nearby orbs", "Dash more often",
                "Shield lasts longer", "Begin with protection"};

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 20));
        String[] keys = upgrades.keySet().toArray(new String[0]);
        int y = 200;

        for (int i = 0; i < keys.length; i++) {
            int level = upgrades.get(keys[i]);
            int cost = (level + 1) * 100;
            boolean maxed = level >= 5;
            boolean canAfford = currency >= cost;
            boolean isSelected = i == selectedShopItem;

            Color bgColor = isSelected ? Color.rgb(50, 50, 80) : Color.rgb(30, 30, 40);
            gc.setFill(bgColor);
            gc.fillRoundRect(100, y, 800, 70, 10, 10);

            gc.setFill(Color.WHITE);
            gc.fillText(upgradeNames[i], 120, y + 30);
            gc.setFont(Font.font("Arial", FontWeight.NORMAL, 16));
            gc.setFill(Color.LIGHTGRAY);
            gc.fillText(upgradeDescs[i], 120, y + 55);

            // Level dots
            for (int j = 0; j < 5; j++) {
                Color dotColor = j < level ? Color.GOLD : Color.GRAY;
                gc.setFill(dotColor);
                gc.fillOval(600 + j * 25, y + 25, 15, 15);
            }

            gc.setFont(Font.font("Arial", FontWeight.BOLD, 20));
            if (maxed) {
                gc.setFill(Color.LIGHTGREEN);
                gc.fillText("MAXED", 760, y + 40);
            } else {
                Color costColor = canAfford ? Color.GOLD : Color.RED;
                gc.setFill(costColor);
                gc.fillText(cost + " ⚡", 760, y + 40);
            }

            gc.setFont(Font.font("Arial", FontWeight.NORMAL, 20));
            y += 85;
        }

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 18));
        gc.setFill(Color.WHITE);
        gc.fillText("↑↓ Navigate  |  ENTER Purchase  |  ESC Back", WIDTH / 2 - 220, HEIGHT - 30);
    }

    private void renderAchievements(GraphicsContext gc) {
        gc.setFill(Color.rgb(10, 15, 25));
        gc.fillRect(0, 0, WIDTH, HEIGHT);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 48));
        gc.setFill(Color.hsb(280, 0.8, 1.0));
        gc.fillText("ACHIEVEMENTS", WIDTH / 2 - 200, 80);

        int unlocked = (int) achievements.values().stream().filter(a -> a.unlocked).count();
        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 24));
        gc.setFill(Color.WHITE);
        gc.fillText(unlocked + " / " + achievements.size() + " Unlocked", WIDTH / 2 - 100, 130);

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 20));
        int y = 200;
        int col = 0;

        for (Achievement ach : achievements.values()) {
            int x = 100 + col * 450;

            Color bgColor = ach.unlocked ? Color.rgb(40, 60, 40) : Color.rgb(30, 30, 30);
            gc.setFill(bgColor);
            gc.fillRoundRect(x, y, 400, 80, 10, 10);

            // Icon
            Color iconColor = ach.unlocked ? Color.GOLD : Color.GRAY;
            gc.setFill(iconColor);
            gc.fillOval(x + 15, y + 15, 50, 50);
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 30));
            gc.setFill(Color.WHITE);
            gc.fillText("★", x + 28, y + 50);

            gc.setFont(Font.font("Arial", FontWeight.BOLD, 18));
            Color textColor = ach.unlocked ? Color.WHITE : Color.GRAY;
            gc.setFill(textColor);
            gc.fillText(ach.name, x + 80, y + 30);

            gc.setFont(Font.font("Arial", FontWeight.NORMAL, 14));
            gc.setFill(Color.LIGHTGRAY);
            gc.fillText(ach.description, x + 80, y + 55);

            col++;
            if (col >= 2) {
                col = 0;
                y += 100;
            }
        }

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 18));
        gc.setFill(Color.WHITE);
        gc.fillText("Each achievement rewards 50 ⚡", WIDTH / 2 - 150, HEIGHT - 60);
        gc.fillText("Press ENTER or ESC to return", WIDTH / 2 - 130, HEIGHT - 30);
    }

    private void renderInstructions(GraphicsContext gc) {
        gc.setFill(Color.rgb(15, 15, 25));
        gc.fillRect(0, 0, WIDTH, HEIGHT);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 48));
        gc.setFill(Color.hsb(180, 0.8, 1.0));
        gc.fillText("HOW TO PLAY", WIDTH / 2 - 160, 60);

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 18));
        gc.setFill(Color.WHITE);

        String[] instructions = {
                "🎨 OBJECTIVE: Survive by maintaining your color in a grayscale world!",
                "",
                "⌨️ CONTROLS:",
                "  • WASD / Arrow Keys - Move your character",
                "  • SHIFT - Dash (invincible, destroys enemies)",
                "  • SPACE - Color Blast (pushes enemies, collects orbs)",
                "  • ESC - Pause game",
                "",
                "🎯 GAMEPLAY:",
                "  • Collect colored orbs to restore saturation",
                "  • Build combos by collecting orbs quickly (2s window)",
                "  • Higher combos = more points per orb",
                "  • Avoid gray enemies or use abilities to destroy them",
                "",
                "⚡ POWER-UPS:",
                "  • Shield (Blue) - 5s protection, destroy enemies on contact",
                "  • Speed (Yellow) - Move 75% faster temporarily",
                "  • Magnet (Purple) - Attract orbs from 150px radius",
                "",
                "👾 ENEMY TYPES:",
                "  • Basic (Gray) - Chases you slowly",
                "  • Fast (Dark Gray) - Fast pursuit",
                "  • Tank (Large Gray) - Slow but deals more damage",
                "  • Turret (Static) - Shoots projectiles",
                "",
                "🏆 PROGRESSION:",
                "  • Reach score threshold to advance levels",
                "  • Every 5 levels face a challenging BOSS",
                "  • Earn currency to buy permanent upgrades",
                "  • Unlock achievements for bonus rewards",
                "  • Choose difficulty mode for extra challenge",
                "",
                "💡 TIPS:",
                "  • Use dash to escape dangerous situations",
                "  • Save Color Blast for emergencies",
                "  • Higher combos dramatically increase score",
                "  • Obstacles appear from level 3 onwards",
                "  • Boss attacks in patterns - learn to dodge!",
                "",
                "Press ENTER to return"
        };

        int y = 120;
        for (String line : instructions) {
            if (line.startsWith("🎨") || line.startsWith("⌨️") || line.startsWith("🎯") ||
                    line.startsWith("⚡") || line.startsWith("👾") || line.startsWith("🏆") ||
                    line.startsWith("💡")) {
                gc.setFont(Font.font("Arial", FontWeight.BOLD, 20));
                gc.setFill(Color.hsb((y * 5) % 360, 0.8, 1.0));
            } else {
                gc.setFont(Font.font("Arial", FontWeight.NORMAL, 16));
                gc.setFill(Color.WHITE);
            }
            gc.fillText(line, 80, y);
            y += 24;
        }
    }

    private void renderGame(GraphicsContext gc) {
        Color bgColor = Color.hsb(200, worldSaturation * 0.3, 0.1);
        gc.setFill(bgColor);
        gc.fillRect(0, 0, WIDTH, HEIGHT);

        gc.setStroke(Color.hsb(200, worldSaturation * 0.5, 0.2));
        gc.setLineWidth(1);
        double time = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < WIDTH; i += 80) {
            for (int j = 0; j < HEIGHT; j += 80) {
                double offset = Math.sin(time + (i + j) * 0.01) * 3;
                gc.strokeOval(i + offset, j + offset, 15, 15);
            }
        }

        // Draw particles
        for (Particle p : particles) {
            gc.setGlobalAlpha(p.life);
            gc.setFill(p.color);
            gc.fillOval(p.x - p.size, p.y - p.size, p.size * 2, p.size * 2);
            gc.setGlobalAlpha(1.0);
        }

        // Draw obstacles
        for (Obstacle obs : obstacles) {
            gc.setFill(Color.rgb(40, 40, 45));
            gc.fillOval(obs.x - obs.size, obs.y - obs.size, obs.size * 2, obs.size * 2);
            gc.setStroke(Color.rgb(60, 60, 65));
            gc.setLineWidth(3);
            gc.strokeOval(obs.x - obs.size, obs.y - obs.size, obs.size * 2, obs.size * 2);
        }

        // Draw power-ups
        double currentTime = System.currentTimeMillis();
        for (PowerUp powerUp : powerUps) {
            double pulse = Math.sin(currentTime / 200.0) * 0.3 + 0.7;
            gc.setGlobalAlpha(0.3 * pulse);
            gc.setFill(powerUp.color);
            gc.fillOval(powerUp.x - powerUp.size * 1.5, powerUp.y - powerUp.size * 1.5,
                    powerUp.size * 3, powerUp.size * 3);
            gc.setGlobalAlpha(1.0);
            gc.fillOval(powerUp.x - powerUp.size, powerUp.y - powerUp.size,
                    powerUp.size * 2, powerUp.size * 2);
        }

        // Draw color orbs
        double pulse = Math.sin(currentTime / 200.0) * 0.3 + 0.7;
        for (ColorOrb orb : colorOrbs) {
            gc.setFill(orb.color);
            gc.fillOval(orb.x - orb.size, orb.y - orb.size, orb.size * 2, orb.size * 2);
            gc.setGlobalAlpha(0.25 * pulse);
            gc.fillOval(orb.x - orb.size * 1.4, orb.y - orb.size * 1.4, orb.size * 2.8, orb.size * 2.8);
            gc.setGlobalAlpha(1.0);
        }

        // Draw enemies
        for (Enemy enemy : enemies) {
            gc.setFill(Color.rgb(20, 20, 20, 0.3));
            gc.fillOval(enemy.x - enemy.size + 3, enemy.y - enemy.size + 3, enemy.size * 2, enemy.size * 2);

            gc.setFill(enemy.color);
            gc.fillOval(enemy.x - enemy.size, enemy.y - enemy.size, enemy.size * 2, enemy.size * 2);

            if (enemy.type != EnemyType.PROJECTILE) {
                gc.setFill(Color.RED);
                gc.fillOval(enemy.x - 5, enemy.y - 5, 10, 10);
            }
        }

        // Draw boss
        if (currentBoss != null) {
            // Boss shadow
            gc.setFill(Color.rgb(10, 10, 10, 0.4));
            gc.fillOval(currentBoss.x - currentBoss.size + 10, currentBoss.y - currentBoss.size + 10,
                    currentBoss.size * 2, currentBoss.size * 2);

            // Boss body
            gc.setFill(Color.rgb(40, 40, 40));
            gc.fillOval(currentBoss.x - currentBoss.size, currentBoss.y - currentBoss.size,
                    currentBoss.size * 2, currentBoss.size * 2);

            // Boss eyes
            gc.setFill(Color.RED);
            gc.fillOval(currentBoss.x - 20, currentBoss.y - 10, 15, 15);
            gc.fillOval(currentBoss.x + 5, currentBoss.y - 10, 15, 15);

            // Boss health bar
            double healthPercent = currentBoss.health / currentBoss.maxHealth;
            gc.setFill(Color.rgb(60, 60, 60));
            gc.fillRect(currentBoss.x - 50, currentBoss.y - currentBoss.size - 30, 100, 10);
            gc.setFill(Color.hsb(120 * healthPercent, 0.8, 0.8));
            gc.fillRect(currentBoss.x - 50, currentBoss.y - currentBoss.size - 30, 100 * healthPercent, 10);
        }

        // Draw player
        double renderSaturation = Math.max(0.0, Math.min(1.0, player.saturation));

        // Dash trail
        if (player.isDashing) {
            gc.setGlobalAlpha(0.5);
            for (int i = 0; i < 5; i++) {
                double trailX = player.x - player.dashDx * 0.01 * i;
                double trailY = player.y - player.dashDy * 0.01 * i;
                gc.setFill(Color.hsb(player.hue, renderSaturation * 0.8, 0.9));
                gc.fillOval(trailX - PLAYER_SIZE * 0.8, trailY - PLAYER_SIZE * 0.8,
                        PLAYER_SIZE * 1.6, PLAYER_SIZE * 1.6);
            }
            gc.setGlobalAlpha(1.0);
        }

        // Shield effect
        if (player.shieldTime > 0) {
            double shieldPulse = Math.sin(currentTime / 100.0) * 0.3 + 0.7;
            gc.setStroke(Color.hsb(200, 0.8, 1.0, shieldPulse));
            gc.setLineWidth(5);
            gc.strokeOval(player.x - PLAYER_SIZE * 1.4, player.y - PLAYER_SIZE * 1.4,
                    PLAYER_SIZE * 2.8, PLAYER_SIZE * 2.8);
        }

        // Magnet effect
        if (player.magnetTime > 0) {
            double magnetPulse = Math.sin(currentTime / 150.0);
            gc.setStroke(Color.hsb(280, 0.8, 1.0, 0.5));
            gc.setLineWidth(2);
            for (int i = 0; i < 3; i++) {
                double size = PLAYER_SIZE * (1.5 + i * 0.4 + magnetPulse * 0.2);
                gc.strokeOval(player.x - size, player.y - size, size * 2, size * 2);
            }
        }

        // Player body
        gc.setFill(Color.hsb(player.hue, renderSaturation, 0.9));
        gc.fillOval(player.x - PLAYER_SIZE, player.y - PLAYER_SIZE, PLAYER_SIZE * 2, PLAYER_SIZE * 2);

        if (renderSaturation > 0.5) {
            gc.setGlobalAlpha(0.3 * renderSaturation);
            gc.setFill(Color.hsb(player.hue, renderSaturation, 1.0));
            gc.fillOval(player.x - PLAYER_SIZE * 1.2, player.y - PLAYER_SIZE * 1.2,
                    PLAYER_SIZE * 2.4, PLAYER_SIZE * 2.4);
            gc.setGlobalAlpha(1.0);
        }

        renderHUD(gc);
    }

    private void renderHUD(GraphicsContext gc) {
        // Level and Boss indicator
        gc.setFill(Color.rgb(0, 0, 0, 0.8));
        gc.fillRoundRect(10, 10, 140, 50, 10, 10);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 24));
        if (bossLevel) {
            gc.setFill(Color.RED);
            gc.fillText("BOSS FIGHT!", 20, 42);
        } else {
            gc.setFill(Color.hsb(60, 0.8, 1.0));
            gc.fillText("LEVEL " + currentLevel, 25, 42);
        }

        // Score
        gc.setFill(Color.rgb(0, 0, 0, 0.8));
        gc.fillRoundRect(WIDTH - 210, 10, 200, 50, 10, 10);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 24));
        gc.setFill(Color.WHITE);
        gc.fillText("Score: " + score, WIDTH - 200, 42);

        // Combo counter
        if (comboCount > 1) {
            gc.setFill(Color.rgb(0, 0, 0, 0.8));
            gc.fillRoundRect(WIDTH - 210, 70, 200, 40, 10, 10);
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 28));
            gc.setFill(Color.hsb(60, 1.0, 1.0));
            gc.fillText("COMBO x" + comboCount, WIDTH - 195, 100);
        }

        // Health bar
        gc.setFill(Color.rgb(0, 0, 0, 0.8));
        gc.fillRoundRect(10, 70, 250, 40, 10, 10);
        gc.setFill(Color.rgb(60, 60, 60));
        gc.fillRoundRect(15, 75, 240, 30, 8, 8);

        double displaySaturation = Math.max(0.0, Math.min(1.0, player.saturation));
        gc.setFill(Color.hsb(120 * displaySaturation, 0.8, 0.8));
        gc.fillRoundRect(15, 75, 240 * displaySaturation, 30, 8, 8);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 18));
        gc.setFill(Color.WHITE);
        gc.fillText("Color: " + (int)(displaySaturation * 100) + "%", 20, 97);

        // Progress bar
        if (!bossLevel) {
            int nextLevelScore = levelThreshold * currentLevel;
            double progress = Math.min(1.0, (double) score / nextLevelScore);

            gc.setFill(Color.rgb(0, 0, 0, 0.8));
            gc.fillRoundRect(10, 120, 250, 30, 10, 10);
            gc.setFill(Color.hsb(280, 0.6, 0.6));
            gc.fillRoundRect(12, 122, 246 * progress, 26, 8, 8);

            gc.setFont(Font.font("Arial", FontWeight.NORMAL, 16));
            gc.setFill(Color.WHITE);
            gc.fillText("Next: " + score + " / " + nextLevelScore, 20, 140);
        }

        // Ability cooldowns
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 16));

        // Dash
        gc.setFill(Color.rgb(0, 0, 0, 0.8));
        gc.fillRoundRect(10, HEIGHT - 100, 120, 40, 8, 8);
        if (dashCooldown > 0) {
            gc.setFill(Color.GRAY);
            gc.fillText("DASH: " + String.format("%.1f", dashCooldown), 20, HEIGHT - 72);
        } else {
            gc.setFill(Color.LIGHTGREEN);
            gc.fillText("DASH: READY", 20, HEIGHT - 72);
        }

        // Special ability
        gc.setFill(Color.rgb(0, 0, 0, 0.8));
        gc.fillRoundRect(10, HEIGHT - 50, 180, 40, 8, 8);
        if (specialAbilityCooldown > 0) {
            gc.setFill(Color.GRAY);
            gc.fillText("COLOR BLAST: " + String.format("%.1f", specialAbilityCooldown), 20, HEIGHT - 22);
        } else {
            gc.setFill(Color.LIGHTGREEN);
            gc.fillText("COLOR BLAST: READY", 20, HEIGHT - 22);
        }

        // Controls hint
        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 14));
        gc.setFill(Color.WHITE);
        gc.fillText("SHIFT-Dash  SPACE-Blast  ESC-Pause", WIDTH - 280, HEIGHT - 15);
    }

    private void renderPauseMenu(GraphicsContext gc) {
        gc.setGlobalAlpha(0.85);
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, WIDTH, HEIGHT);
        gc.setGlobalAlpha(1.0);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 72));
        gc.setFill(Color.WHITE);
        gc.fillText("PAUSED", WIDTH / 2 - 140, HEIGHT / 2 - 50);

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 28));
        gc.fillText("ESC - Resume", WIDTH / 2 - 85, HEIGHT / 2 + 30);
        gc.fillText("Q - Quit to Menu", WIDTH / 2 - 105, HEIGHT / 2 + 70);
    }

    private void renderLevelComplete(GraphicsContext gc) {
        gc.setGlobalAlpha(0.9);
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, WIDTH, HEIGHT);
        gc.setGlobalAlpha(1.0);

        double pulse = Math.sin(transitionTimer * 3) * 0.2 + 0.8;

        if (bossLevel) {
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 72));
            gc.setFill(Color.GOLD);
            gc.fillText("BOSS", WIDTH / 2 - 120, HEIGHT / 2 - 100);
            gc.fillText("DEFEATED!", WIDTH / 2 - 200, HEIGHT / 2 - 20);
        } else {
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 64));
            gc.setFill(Color.hsb(120, pulse, 1.0));
            gc.fillText("LEVEL " + currentLevel, WIDTH / 2 - 160, HEIGHT / 2 - 80);
            gc.fillText("COMPLETE!", WIDTH / 2 - 180, HEIGHT / 2);
        }

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 32));
        gc.setFill(Color.WHITE);
        gc.fillText("Score: " + score, WIDTH / 2 - 80, HEIGHT / 2 + 80);

        if (longestCombo > 1) {
            gc.setFill(Color.GOLD);
            gc.fillText("Best Combo: " + longestCombo + "x", WIDTH / 2 - 110, HEIGHT / 2 + 120);
        }

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 24));
        gc.setFill(Color.LIGHTGREEN);
        gc.fillText("Earned: " + (bossLevel ? 200 : 50) + " ⚡", WIDTH / 2 - 70, HEIGHT / 2 + 160);

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 20));
        gc.setFill(Color.WHITE);
        gc.fillText("Press SPACE to continue", WIDTH / 2 - 130, HEIGHT / 2 + 200);
    }

    private void renderGameOver(GraphicsContext gc) {
        gc.setGlobalAlpha(0.85);
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, WIDTH, HEIGHT);
        gc.setGlobalAlpha(1.0);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 72));
        gc.setFill(Color.hsb(0, 0, 0.5));
        gc.fillText("GAME OVER", WIDTH / 2 - 220, HEIGHT / 2 - 100);

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 36));
        gc.setFill(Color.WHITE);
        gc.fillText("Final Score: " + score, WIDTH / 2 - 130, HEIGHT / 2 - 20);
        gc.fillText("Level Reached: " + currentLevel, WIDTH / 2 - 150, HEIGHT / 2 + 30);
        gc.fillText("Best Combo: " + longestCombo + "x", WIDTH / 2 - 130, HEIGHT / 2 + 80);

        if (score == highScore && highScore > 0) {
            gc.setFill(Color.GOLD);
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 42));
            gc.fillText("★ NEW HIGH SCORE! ★", WIDTH / 2 - 220, HEIGHT / 2 + 140);
        } else if (highScore > 0) {
            gc.setFill(Color.LIGHTGRAY);
            gc.fillText("High Score: " + highScore, WIDTH / 2 - 130, HEIGHT / 2 + 130);
        }

        int earnedCurrency = score / 10;
        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 28));
        gc.setFill(Color.LIGHTGREEN);
        gc.fillText("Earned: " + earnedCurrency + " ⚡", WIDTH / 2 - 80, HEIGHT / 2 + 180);

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 24));
        gc.setFill(Color.WHITE);
        gc.fillText("SPACE - Retry  |  ESC - Menu", WIDTH / 2 - 180, HEIGHT / 2 + 230);
    }

    private void spawnColorOrb() {
        double x = random.nextDouble() * (WIDTH - 100) + 50;
        double y = random.nextDouble() * (HEIGHT - 100) + 50;
        double hue = random.nextDouble() * 360;
        colorOrbs.add(new ColorOrb(x, y, hue));
    }

    private void spawnEnemy() {
        double x, y;
        if (random.nextBoolean()) {
            x = random.nextBoolean() ? 0 : WIDTH;
            y = random.nextDouble() * HEIGHT;
        } else {
            x = random.nextDouble() * WIDTH;
            y = random.nextBoolean() ? 0 : HEIGHT;
        }

        EnemyType type = EnemyType.BASIC;
        if (currentLevel >= 3) {
            double rand = random.nextDouble();
            if (rand < 0.3) type = EnemyType.FAST;
            else if (rand < 0.5) type = EnemyType.TANK;
            else if (rand < 0.65 && currentLevel >= 5) type = EnemyType.TURRET;
        }

        enemies.add(new Enemy(x, y, type));
    }

    private void spawnObstacle() {
        double x = random.nextDouble() * (WIDTH - 200) + 100;
        double y = random.nextDouble() * (HEIGHT - 200) + 100;
        obstacles.add(new Obstacle(x, y));
    }

    private void spawnPowerUp() {
        if (powerUps.size() < 3) {
            double x = random.nextDouble() * (WIDTH - 100) + 50;
            double y = random.nextDouble() * (HEIGHT - 100) + 50;
            PowerUpType type = PowerUpType.values()[random.nextInt(PowerUpType.values().length)];
            powerUps.add(new PowerUp(x, y, type));
        }
    }

    private void applyPowerUp(PowerUp powerUp) {
        score += 25;
        double bonus = upgrades.get("shield_duration");
        switch (powerUp.type) {
            case SHIELD:
                player.shieldTime = 5.0 + bonus;
                player.powerupsUsed.add("shield");
                break;
            case SPEED:
                player.speedBoost = 150;
                player.powerupsUsed.add("speed");
                break;
            case MAGNET:
                player.magnetTime = 7.0;
                player.powerupsUsed.add("magnet");
                break;
        }

        if (player.powerupsUsed.size() >= 3) {
            unlockAchievement("collector");
        }
    }

    private void createParticles(double x, double y, Color color, int count) {
        for (int i = 0; i < count; i++) {
            particles.add(new Particle(x, y, color));
        }
    }

    private double distance(double x1, double y1, double x2, double y2) {
        return Math.sqrt(Math.pow(x2 - x1, 2) + Math.pow(y2 - y1, 2));
    }

    // Classes
    class Player {
        double x, y, hue = 180, saturation = 1.0;
        double speedBoost = 0, shieldTime = 0, magnetTime = 0;
        boolean isDashing = false;
        double dashTime = 0, dashDx = 0, dashDy = 0;
        int dashEnemiesHit = 0;
        Set<String> powerupsUsed = new HashSet<>();

        Player(double x, double y) { this.x = x; this.y = y; }
    }

    class ColorOrb {
        double x, y, size = 12;
        Color color;

        ColorOrb(double x, double y, double hue) {
            this.x = x; this.y = y;
            this.color = Color.hsb(hue, 1.0, 1.0);
        }
    }

    enum EnemyType { BASIC, FAST, TANK, TURRET, PROJECTILE }

    class Enemy {
        double x, y, size, speed = 80;
        EnemyType type;
        Color color;
        double vx = 0, vy = 0, lifetime = 5.0, shootTimer = 3.0;

        Enemy(double x, double y, EnemyType type) {
            this.x = x; this.y = y; this.type = type;
            switch (type) {
                case FAST:
                    size = 15; color = Color.rgb(70, 70, 70); break;
                case TANK:
                    size = 30; color = Color.rgb(50, 50, 50); break;
                case TURRET:
                    size = 25; color = Color.rgb(65, 65, 70); break;
                case PROJECTILE:
                    size = 8; color = Color.rgb(80, 80, 80); break;
                default:
                    size = 20; color = Color.rgb(60, 60, 60);
            }
        }
    }

    class Boss {
        double x, y, size = 80, speed = 60;
        double health, maxHealth;
        double attackTimer = 2.0, phaseTimer = 0, angle = 0;

        Boss(double x, double y, int level) {
            this.x = x; this.y = y;
            this.maxHealth = 1000 + level * 500;
            this.health = maxHealth;
        }
    }

    enum PowerUpType { SHIELD, SPEED, MAGNET }

    class PowerUp {
        double x, y, size = 15, lifetime = 10.0;
        PowerUpType type;
        Color color;

        PowerUp(double x, double y, PowerUpType type) {
            this.x = x; this.y = y; this.type = type;
            switch (type) {
                case SHIELD: color = Color.hsb(200, 0.8, 1.0); break;
                case SPEED: color = Color.hsb(60, 0.8, 1.0); break;
                case MAGNET: color = Color.hsb(280, 0.8, 1.0); break;
            }
        }
    }

    class Particle {
        double x, y, vx, vy, life, size;
        Color color;

        Particle(double x, double y, Color color) {
            this.x = x; this.y = y; this.color = color;
            Random r = new Random();
            double angle = r.nextDouble() * Math.PI * 2;
            double speed = r.nextDouble() * 100 + 50;
            vx = Math.cos(angle) * speed;
            vy = Math.sin(angle) * speed;
            life = 1.0;
            size = r.nextDouble() * 4 + 2;
        }

        void update(double dt) {
            x += vx * dt; y += vy * dt;
            life -= dt * 2;
        }
    }

    class Obstacle {
        double x, y, size = 40;

        Obstacle(double x, double y) { this.x = x; this.y = y; }
    }

    class Achievement {
        String name, description;
        boolean unlocked;

        Achievement(String name, String desc, boolean unlocked) {
            this.name = name; this.description = desc; this.unlocked = unlocked;
        }
    }

    public static void main(String[] args) { launch(args); }
}

