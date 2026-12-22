pipeline {
    agent any
    parameters {
        choice(name: 'APP_ENV', choices: ['dev', 'test'], description: 'Окружение приложения')
        booleanParam(name: 'BREAK_CONFIG', defaultValue: false,
                description: 'Эксперимент: испортить развернутую конфигурацию и проверить откат')
    }
    options {
        disableConcurrentBuilds()
    }
    environment {
        DEPLOY_DIR = 'C:\\JenkinsDeploy\\library-system'
        POWERSHELL = 'C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe -NoProfile -ExecutionPolicy Bypass'
        JAVA_HOME = 'D:\\JDK'
        PATH = "D:\\JDK\\bin;C:\\Windows\\System32;C:\\Windows;${env.PATH}"
        CONFIG_FILE = "config/${params.APP_ENV}.properties"
        JAVA_OPTS = '-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8'
    }
    stages {
        stage('Checkout') {
            steps { checkout scm }
        }
        stage('Validate Parameters') {
            steps {
                script {
                    if (!['dev', 'test'].contains(params.APP_ENV)) {
                        error "Неподдерживаемое окружение: ${params.APP_ENV}"
                    }
                }
                echo "Выбрано окружение: ${params.APP_ENV}, файл: ${env.CONFIG_FILE}"
            }
        }
        stage('Build') {
            steps { bat 'mvn clean compile' }
        }
        stage('Static Analysis') {
            steps { bat 'mvn checkstyle:check' }
        }
        stage('Test') {
            steps { bat 'mvn test' }
        }
        stage('Package') {
            steps {
                bat 'mvn package'
                archiveArtifacts artifacts: 'target/library-app.jar', fingerprint: true
            }
        }
        stage('Config Check') {
            steps {
                bat 'java %JAVA_OPTS% -Dapp.config=%CONFIG_FILE% -jar target/library-app.jar --check'
            }
        }
        stage('Deploy') {
            steps {
                script {
                    def breakFlag = params.BREAK_CONFIG ? '-BreakConfig' : ''
                    bat "%POWERSHELL% -File scripts\\deploy.ps1 -DeployDir \"%DEPLOY_DIR%\" -Environment %APP_ENV% ${breakFlag}"
                }
            }
        }
        stage('Run and Verify') {
            steps {
                withCredentials([string(credentialsId: 'library-extend-key', variable: 'LIBRARY_EXTEND_KEY')]) {
                    bat '%POWERSHELL% -File scripts\\run-verify.ps1 -DeployDir "%DEPLOY_DIR%" -Environment %APP_ENV%'
                }
            }
        }
    }
    post {
        success { echo "Развертывание успешно: ${env.DEPLOY_DIR}, окружение ${params.APP_ENV}" }
        failure { echo 'Pipeline завершился с ошибкой. Причина указана в Console Output выше.' }
    }
}
