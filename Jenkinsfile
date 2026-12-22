pipeline {
    agent any
    parameters {
        choice(name: 'APP_ENV', choices: ['dev', 'test'], description: 'Окружение приложения')
    }
    environment {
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
        stage('Run Demo') {
            steps {
                withCredentials([string(credentialsId: 'library-extend-key', variable: 'LIBRARY_EXTEND_KEY')]) {
                    bat 'java %JAVA_OPTS% -Dapp.config=%CONFIG_FILE% -jar target/library-app.jar --demo'
                }
            }
        }
    }
}
