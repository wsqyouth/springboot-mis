# Spring Boot 用户注册登录系统（Docker部署续篇）

本文承接前文3\.6\.2编写Dockerfile内容，继续讲解Mac本地Docker镜像构建、容器启动、部署验证及后续优化，全程贴合Go程序员视角，类比Go项目Docker部署流程，步骤清晰可复现，确保能顺利完成Spring Boot项目的容器化部署。

## 3\.6\.3 构建Docker镜像（Mac终端）

前文已完成打包命令和镜像构建命令的基础操作，此处补充完整步骤、构建验证及常见问题，确保镜像构建成功。

1. 终端进入项目根目录，先执行打包命令，生成jar包（若已执行可跳过，确保build/libs目录下有对应jar包）：`\./gradlew build`说明：打包过程中会执行项目测试用例，若测试用例失败会导致打包失败，可执行`\./gradlew build \-x test`跳过测试，直接打包（适合开发调试阶段）。

2. 执行Docker镜像构建命令（镜像名称自定义，如user\-register:v1\.0）：
        `docker build \-t user\-register:v1\.0 \.`关键说明：

    - 命令末尾的“\.”不可省略，代表当前目录（Dockerfile所在目录），Docker会从当前目录读取Dockerfile进行构建；

    - \-t 参数用于指定镜像的名称和版本，格式为“镜像名:版本号”，版本号可自定义（如v1\.0、latest），便于后续镜像管理（类比Go项目Docker镜像命名规范）；

    - 构建过程中，Docker会自动拉取基础镜像（openjdk:8\-jdk\-alpine），若网络较慢，可配置Docker镜像源（后续补充）。

3. 构建成功后，查看镜像：
        `docker images`执行命令后，终端会显示所有本地Docker镜像，若出现如下信息，说明镜像构建成功：`REPOSITORY        TAG       IMAGE ID       CREATED        SIZE
user\-register     v1\.0      1234567890ab   1 minute ago   120MB`说明：openjdk:8\-jdk\-alpine基础镜像体积较小，加上Spring Boot项目jar包，最终镜像体积通常在100\-200MB，符合容器化部署的轻量需求（类比Go项目编译后的二进制镜像体积优势）。

常见问题：

- 构建失败提示“no such file or directory”：检查jar包名称是否与Dockerfile中COPY命令的jar包名称一致，确认build/libs目录下是否存在对应jar包，若不一致，修改Dockerfile中的jar包名称或重新打包；

- 拉取基础镜像超时：打开Docker Desktop，进入Settings → Docker Engine，添加国内镜像源（如阿里云、网易镜像），重启Docker后重新构建，示例镜像源配置：
        `\{
  \&\#34;registry\-mirrors\&\#34;: \[
    \&\#34;https://docker\.mirrors\.aliyun\.com\&\#34;,
    \&\#34;https://hub\-mirror\.c\.163\.com\&\#34;
  \]
\}`

- 权限不足：终端执行命令时提示“permission denied”，在命令前添加sudo（如`sudo docker build \-t user\-register:v1\.0 \.`），输入Mac用户密码即可。

## 3\.6\.4 启动Docker容器（Mac本地）

镜像构建成功后，即可启动Docker容器，类比Go项目启动Docker容器，通过命令映射端口，确保外部能访问Spring Boot接口。

1. 执行容器启动命令：`docker run \-d \-p 8080:8080 \-\-name user\-register\-container user\-register:v1\.0`命令参数说明（重点，类比Go项目Docker启动参数）：

    - \-d：后台运行容器（守护进程模式），避免终端关闭后容器停止（类比Go项目后台运行二进制文件）；

    - \-p 8080:8080：端口映射，格式为“宿主机端口:容器端口”，此处将Mac本地8080端口映射到容器8080端口，外部通过http://localhost:8080访问接口；

    - \-\-name user\-register\-container：给容器命名，便于后续管理（如停止、删除容器），可自定义名称；

    - user\-register:v1\.0：指定启动的镜像名称和版本，必须与构建时的镜像名称、版本一致。

2. 验证容器是否启动成功：`docker ps`执行命令后，若终端显示如下信息，说明容器启动成功：`CONTAINER ID   IMAGE                COMMAND                  CREATED        STATUS        PORTS                    NAMES
abcdef123456   user\-register:v1\.0   \&\#34;java \-jar /app/user…\&\#34;   2 minutes ago  Up 2 minutes  0\.0\.0\.0:8080\-\&gt;8080/tcp   user\-register\-container`关键查看：STATUS为Up，说明容器正常运行；PORTS为0\.0\.0\.0:8080\-\&gt;8080/tcp，说明端口映射成功。

3. 查看容器运行日志（可选，用于调试）：
       `docker logs \-f user\-register\-container`说明：\-f参数用于实时查看日志，与Spring Boot启动日志一致，可看到Tomcat启动、数据库初始化等信息，若启动失败，可通过日志排查问题（类比Go项目查看运行日志）。

常见问题：

- 容器启动失败，提示“port is already allocated”：Mac本地8080端口已被占用（如Spring Boot服务未停止），停止占用端口的服务，或修改端口映射（如\-p 8081:8080），重新启动容器；

- 容器启动后立即退出：查看日志（docker logs 容器ID），大概率是jar包路径错误或jar包损坏，重新打包后重新构建镜像、启动容器；

- 无法访问接口：检查容器是否正常运行（docker ps），端口映射是否正确，防火墙是否放行8080端口（Mac本地防火墙默认放行，无需额外配置）。

## 3\.6\.5 容器化部署验证（Mac本地）

容器启动成功后，类比Go项目Docker部署后的接口测试，通过Postman和H2控制台验证服务可用性，确保部署成功。

### 3\.6\.5\.1 接口测试（Postman）

测试步骤与前文3\.5\.2一致，接口URL仍为http://localhost:8080/user/register和http://localhost:8080/user/login，测试流程不变：

1. 测试注册接口：发送JSON参数，验证用户名唯一校验、注册成功/失败响应；

2. 测试登录接口：使用注册成功的账号密码，验证登录成功/失败响应；

3. 验证AOP日志：通过docker logs命令查看容器日志，确认接口请求、响应日志正常打印。

说明：容器化部署后，接口访问方式与本地启动完全一致，因为端口映射已将容器端口暴露到Mac本地，外部无需额外配置即可访问。

### 3\.6\.5\.2 H2控制台验证（可选）

容器化部署后，H2内存数据库运行在容器内部，需通过端口映射访问控制台，步骤如下：

1. 打开Mac浏览器，访问http://localhost:8080/h2\-console（与本地启动访问地址一致）；

2. 控制台配置（与application\.yml一致）：
        

    - JDBC URL：jdbc:h2:mem:testdb；

    - Username：sa；

    - Password：空（若配置了密码则输入）；

    - 点击「Connect」，进入H2控制台，执行查询SQL（select \* from user），确认注册的用户数据正常插入。

注意：H2内存数据库运行在容器内部，容器停止后，数据会清空（与本地启动一致）；若需要持久化数据，需修改application\.yml中的数据库URL为文件路径，并通过Docker Volume映射容器内的文件到Mac本地（后续补充）。

## 3\.6\.6 Docker容器管理（Mac终端，常用命令）

类比Go项目Docker容器管理，整理Mac终端常用的Docker命令，方便后续操作容器和镜像，提升部署效率：

|操作需求|Docker命令|说明|
|---|---|---|
|停止容器|docker stop 容器名称/容器ID|如docker stop user\-register\-container，停止运行中的容器|
|启动已停止的容器|docker start 容器名称/容器ID|如docker start user\-register\-container，重新启动容器|
|重启容器|docker restart 容器名称/容器ID|如docker restart user\-register\-container，停止后重新启动|
|删除容器|docker rm 容器名称/容器ID|需先停止容器，再删除；加\-f参数可强制删除运行中的容器|
|删除镜像|docker rmi 镜像名称:版本号|需先删除依赖该镜像的所有容器，再删除镜像|
|查看所有容器（含停止）|docker ps \-a|便于查看已停止的容器，进行删除、重启操作|
|实时查看容器日志|docker logs \-f 容器名称/容器ID|调试容器启动失败、接口异常等问题|

## 3\.6\.7 进阶优化（可选，企业级部署参考）

针对开发调试阶段的容器化部署，补充2个实用进阶优化，贴合企业级部署规范，类比Go项目Docker部署的优化思路。

### 3\.6\.7\.1 数据持久化（Docker Volume）

默认情况下，H2内存数据库数据存储在容器内部，容器停止后数据丢失，可通过Docker Volume将容器内的数据库文件映射到Mac本地，实现数据持久化：

1. 修改application\.yml中的数据库URL，将内存模式改为文件模式：
        `spring:
  datasource:
    url: jdbc:h2:file:/data/testdb \# /data/testdb为容器内的文件路径
    driver\-class\-name: org\.h2\.Driver
    username: sa
    password: `

2. 重新打包、构建镜像（参考3\.6\.3步骤）；

3. 启动容器时，添加Volume映射参数：
        `docker run \-d \-p 8080:8080 \-v \~/docker\-data/user\-register:/data \-\-name user\-register\-container user\-register:v1\.0`说明：\-v \~/docker\-data/user\-register:/data 表示将Mac本地\~/docker\-data/user\-register目录，映射到容器内的/data目录，数据库文件会存储在本地目录，容器停止、删除后，数据仍保留。

### 3\.6\.7\.2 使用Docker Compose管理容器（多容器场景）

若后续项目扩展，需要搭配MySQL、Redis等其他容器，可使用Docker Compose简化多容器管理，类比Go项目使用Docker Compose管理多服务容器，步骤如下：

1. 在项目根目录下新建docker\-compose\.yml文件，编写配置：
        `version: \&\#39;3\.8\&\#39;
services:
  user\-register:
    image: user\-register:v1\.0
    container\_name: user\-register\-container
    ports:
      \- \&\#34;8080:8080\&\#34;
    volumes:
      \- \~/docker\-data/user\-register:/data \# 数据持久化（可选）
    restart: always \# 容器异常停止后自动重启
    environment:
      \- SPRING\_PROFILES\_ACTIVE=prod \# 指定生产环境配置（可选）`

2. 启动容器（无需单独执行docker run命令）：`docker\-compose up \-d`

3. 停止容器（停止所有服务容器）：
        `docker\-compose down`

说明：Docker Compose可统一管理多个容器的启动、停止、配置，后续添加MySQL、Redis等容器，只需在docker\-compose\.yml中补充配置，简化多容器部署流程。

## 3\.6\.8 部署总结

Mac本地Docker容器化部署Spring Boot项目的核心流程的：打包项目 → 编写Dockerfile → 构建镜像 → 启动容器 → 验证部署，全程无需复杂配置，类比Go项目的Docker部署流程，突出“轻量、便捷、可复用”的优势。

关键要点：

- Dockerfile的基础镜像选择openjdk:8\-jdk\-alpine，兼顾体积和兼容性；

- 端口映射是容器外部访问的关键，确保宿主机端口与容器端口一致；

- 常用Docker命令需熟练掌握，便于容器和镜像管理；

- 数据持久化和Docker Compose适合企业级部署，可根据实际需求扩展。

至此，Spring Boot用户注册登录系统的Mac本地开发、测试、Docker容器化部署全流程已完成，所有步骤可复现，代码可直接复用，贴合Go程序员视角，帮助快速掌握Spring Boot实战部署技巧。

> （注：文档部分内容可能由 AI 生成）
