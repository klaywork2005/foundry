// Alternative to GitHub Actions. Use a clean Linux agent with JDK 27 and Node 26.
// An agent without FOUNDRY_TEST_DB_URL uses the test-only in-memory database.
pipeline {
    agent { label 'linux' }

    options {
        timeout(time: 25, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '10'))
        skipStagesAfterUnstable()
    }

    environment {
        CI = 'true'
    }

    stages {
        stage('Verify') {
            parallel {
                stage('Backend') {
                    steps {
                        dir('backend') {
                            sh './mvnw --batch-mode --no-transfer-progress clean verify'
                        }
                    }
                    post {
                        always {
                            junit testResults: 'backend/target/surefire-reports/TEST-*.xml,backend/target/failsafe-reports/TEST-*.xml',
                                  allowEmptyResults: currentBuild.currentResult != 'SUCCESS'
                        }
                    }
                }
                stage('Frontend') {
                    steps {
                        dir('frontend') {
                            sh 'npm ci'
                            sh 'npm run test:ci'
                            sh 'npm run build'
                        }
                    }
                    post {
                        always {
                            junit testResults: 'frontend/test-results/junit.xml',
                                  allowEmptyResults: currentBuild.currentResult != 'SUCCESS'
                        }
                    }
                }
            }
        }
        stage('Archive verified build') {
            steps {
                archiveArtifacts artifacts: 'backend/target/*.jar', fingerprint: true
                archiveArtifacts artifacts: 'frontend/dist/frontend/browser/**'
            }
        }
    }
}
