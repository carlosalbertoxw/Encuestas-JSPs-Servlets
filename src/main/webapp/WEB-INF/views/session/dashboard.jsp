<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/views/template/head.jsp" %>
<%@ include file="/WEB-INF/views/template/nav.jsp" %>
<div class="mt-3">
    <%@ include file="/WEB-INF/views/template/message.jsp" %>
    <h1 class="h4 text-center mb-3"><c:out value="${title}"/></h1>
    <c:if test="${result.totalCount == 0}">
        <p class="text-center text-secondary">Aún no tienes encuestas. Usa «Agregar encuesta» para crear la primera.</p>
    </c:if>
    <c:forEach items="${result.items}" var="item">
        <div class="card mb-3">
            <div class="card-body">
                <h2 class="card-title h5"><c:out value="${item.title}"/></h2>
                <p class="card-text"><c:out value="${item.description}"/></p>
            </div>
            <div class="card-footer d-flex flex-wrap gap-2">
                <a class="btn btn-sm btn-outline-primary"
                   href="${pageContext.request.contextPath}/Poll/Edit/${item.id}">Editar</a>
                <a class="btn btn-sm btn-outline-secondary"
                   href="${pageContext.request.contextPath}/Answer/Answers/${item.id}">Ver respuestas</a>
                <a class="btn btn-sm btn-outline-secondary"
                   href="${pageContext.request.contextPath}/Answer/Add/${item.id}">Responder</a>
                <form action="${pageContext.request.contextPath}/Poll/Delete" method="post" class="ms-auto"
                      data-confirm="¿Estás seguro de borrar este registro?">
                    <input type="hidden" name="id" value="${item.id}">
                    <input type="hidden" name="_csrf" value="${sessionScope.csrf_token}">
                    <button type="submit" class="btn btn-sm btn-outline-danger">Borrar</button>
                </form>
            </div>
        </div>
    </c:forEach>
    <jsp:include page="/WEB-INF/views/template/pager.jsp">
        <jsp:param name="baseUrl" value="${pageContext.request.contextPath}/Poll/Index"/>
    </jsp:include>
</div>
<%@ include file="/WEB-INF/views/template/scripts.jsp" %>
